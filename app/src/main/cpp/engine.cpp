#include <jni.h>
#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdint>
#include <fstream>
#include <mutex>
#include <string>
#include <thread>
#include <vector>
#include "llama.h"
#include "whisper.h"

static std::mutex gate;
static std::atomic<bool> cancelled(false);
static std::atomic<int> last_tokens_generated(0);
static std::atomic<long long> last_elapsed_ms(0);
static std::atomic<bool> backend_initialized(false);

static llama_model *model = nullptr;
static llama_context *ctx = nullptr;
static uint32_t ctx_cap = 0;
static std::string loaded_model_path;
static std::vector<llama_token> cached_tokens;

static whisper_context *speech = nullptr;
static std::string loaded_speech_path;

static bool keep_both_models_in_ram() {
#ifdef __ANDROID__
    std::ifstream meminfo("/proc/meminfo");
    std::string key;
    unsigned long long kb = 0;
    std::string unit;
    while (meminfo >> key >> kb >> unit) {
        if (key == "MemTotal:") {
            // Keep both Whisper (~488 MB) and LLM (~2+ GB) resident on >=10 GB RAM devices (e.g. 16 GB iQOO 16).
            return kb >= 10ULL * 1024ULL * 1024ULL;
        }
    }
    return false;
#else
    return true;
#endif
}

static void free_llm() {
    if (ctx) {
        llama_free(ctx);
        ctx = nullptr;
    }
    ctx_cap = 0;
    cached_tokens.clear();
    if (model) {
        llama_model_free(model);
        model = nullptr;
    }
    loaded_model_path.clear();
}

static void free_whisper() {
    if (speech) {
        whisper_free(speech);
        speech = nullptr;
    }
    loaded_speech_path.clear();
}

static int32_t decode_threads() {
    int hw = static_cast<int>(std::thread::hardware_concurrency());
    if (hw <= 0) return 4;
    if (hw >= 8) return 6;
    return std::max(2, hw);
}

static int32_t batch_threads() {
    int hw = static_cast<int>(std::thread::hardware_concurrency());
    if (hw <= 0) return 4;
    return std::clamp(hw, 4, 8);
}

static size_t valid_utf8_prefix_len(const std::string &s) {
    size_t i = 0;
    const size_t n = s.size();
    while (i < n) {
        unsigned char c = static_cast<unsigned char>(s[i]);
        size_t len = 1;
        if (c < 0x80) len = 1;
        else if ((c >> 5) == 0x6) len = 2;
        else if ((c >> 4) == 0xE) len = 3;
        else if ((c >> 3) == 0x1E) len = 4;
        else { ++i; continue; }
        if (i + len > n) break;
        i += len;
    }
    return i;
}

static std::string bytes(JNIEnv *env, jbyteArray src) {
    if (!src) return {};
    std::string s(env->GetArrayLength(src), 0);
    if (!s.empty()) {
        env->GetByteArrayRegion(src, 0, static_cast<jsize>(s.size()), reinterpret_cast<jbyte *>(s.data()));
    }
    return s;
}

static jbyteArray result(JNIEnv *env, const std::string &s) {
    auto a = env->NewByteArray(static_cast<jsize>(s.size()));
    if (a && !s.empty()) {
        env->SetByteArrayRegion(a, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte *>(s.data()));
    }
    return a;
}

extern "C" JNIEXPORT void JNICALL Java_dev_relay_Models_cancel(JNIEnv *, jobject) {
    cancelled.store(true);
}

extern "C" JNIEXPORT jint JNICALL Java_dev_relay_Models_lastTokens(JNIEnv *, jobject) {
    return last_tokens_generated.load();
}

extern "C" JNIEXPORT jlong JNICALL Java_dev_relay_Models_lastElapsedMs(JNIEnv *, jobject) {
    return static_cast<jlong>(last_elapsed_ms.load());
}

static jbyteArray run_generate(JNIEnv *env, jbyteArray path, jbyteArray input, jint limit, jbyteArray grammar, jobject callback) {
    std::lock_guard<std::mutex> lock(gate);
    cancelled.store(false);
    if (!keep_both_models_in_ram()) {
        free_whisper();
    }

    const std::string model_path = bytes(env, path);
    if (model_path.empty() || limit < 1) return nullptr;
    if (model && loaded_model_path != model_path) {
        free_llm();
    }

    if (!model) {
        if (!backend_initialized.exchange(true)) {
            llama_backend_init();
        }
        auto p = llama_model_default_params();
        p.n_gpu_layers = 0;
        model = llama_model_load_from_file(model_path.c_str(), p);
        if (!model) return nullptr;
        loaded_model_path = model_path;
    }

    const std::string text = bytes(env, input);
    const auto *vocab = llama_model_get_vocab(model);
    if (!vocab) return nullptr;

    int32_t n = llama_tokenize(vocab, text.data(), static_cast<int32_t>(text.size()), nullptr, 0, true, true);
    if (n == INT32_MIN || n == 0) return nullptr;
    if (n < 0) n = -n;

    std::vector<llama_token> tokens(static_cast<size_t>(n));
    int32_t actual = llama_tokenize(vocab, text.data(), static_cast<int32_t>(text.size()), tokens.data(), n, true, true);
    if (actual < 1) return nullptr;
    tokens.resize(static_cast<size_t>(actual));

    const int32_t max_ctx = llama_model_n_ctx_train(model);
    const uint32_t needed = static_cast<uint32_t>(actual) + static_cast<uint32_t>(limit) + 64u;
    if (max_ctx > 0 && needed > static_cast<uint32_t>(max_ctx)) {
        return nullptr;
    }

    uint32_t target_ctx = std::max<uint32_t>(4096u, needed);
    if (max_ctx > 0 && target_ctx > static_cast<uint32_t>(max_ctx)) {
        target_ctx = static_cast<uint32_t>(max_ctx);
    }

    if (!ctx || ctx_cap < needed) {
        if (ctx) {
            llama_free(ctx);
            ctx = nullptr;
        }
        ctx_cap = 0;
        cached_tokens.clear();
        auto params = llama_context_default_params();
        params.abort_callback = [](void *) { return cancelled.load(); };
        params.n_ctx = target_ctx;
        params.n_batch = 512;
        params.n_ubatch = 256;
        params.n_threads = decode_threads();
        params.n_threads_batch = batch_threads();
        ctx = llama_init_from_model(model, params);
        if (!ctx) return nullptr;
        ctx_cap = llama_n_ctx(ctx);
        if (ctx_cap < needed) {
            llama_free(ctx);
            ctx = nullptr;
            ctx_cap = 0;
            return nullptr;
        }
    }

    llama_memory_t mem = llama_get_memory(ctx);
    size_t keep = 0;
    while (keep < cached_tokens.size() && keep + 1 < tokens.size() && cached_tokens[keep] == tokens[keep]) {
        ++keep;
    }
    if (keep == 0) {
        llama_memory_clear(mem, false);
    } else if (!llama_memory_seq_rm(mem, 0, static_cast<llama_pos>(keep), -1)) {
        llama_memory_clear(mem, false);
        keep = 0;
    }
    // Clear cached_tokens until this decode completes cleanly so aborted runs never leave stale KV state.
    cached_tokens.clear();

    auto sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (grammar) {
        const std::string g_str = bytes(env, grammar);
        if (!g_str.empty()) {
            auto *constraint = llama_sampler_init_grammar(vocab, g_str.c_str(), "root");
            if (!constraint) {
                llama_sampler_free(sampler);
                return nullptr;
            }
            llama_sampler_chain_add(sampler, constraint);
        }
    }
    llama_sampler_chain_add(sampler, llama_sampler_init_greedy());

    jmethodID on_chunk = nullptr;
    if (callback) {
        jclass cls = env->GetObjectClass(callback);
        if (cls) {
            on_chunk = env->GetMethodID(cls, "onChunk", "([B)V");
            env->DeleteLocalRef(cls);
        }
    }

    llama_batch_ext *batch = llama_batch_ext_init(ctx);
    if (!batch) {
        llama_sampler_free(sampler);
        return nullptr;
    }

    const auto t_start = std::chrono::steady_clock::now();
    const size_t max_batch = std::max<uint32_t>(1u, llama_n_batch(ctx));
    bool ok = true;
    std::vector<llama_token> committed(tokens.begin(), tokens.begin() + static_cast<ptrdiff_t>(keep));

    for (size_t i = keep; i < tokens.size();) {
        llama_batch_ext_clear(batch);
        size_t added = 0;
        int32_t last_idx = -1;
        for (; i < tokens.size() && added < max_batch; ++i, ++added) {
            last_idx = llama_batch_ext_add_token(batch, 0, tokens[i]);
            if (last_idx < 0) { ok = false; break; }
            llama_pos pos = static_cast<llama_pos>(i);
            llama_batch_ext_set_pos(batch, last_idx, &pos);
        }
        if (!ok) break;
        if (i == tokens.size() && last_idx >= 0) {
            llama_batch_ext_set_output_logits(batch, last_idx, true);
        }
        if (llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch) != 0) {
            ok = false;
            break;
        }
        committed.insert(committed.end(), tokens.begin() + static_cast<ptrdiff_t>(i - added), tokens.begin() + static_cast<ptrdiff_t>(i));
    }

    std::string out;
    std::string stream_buf;
    int generated_count = 0;
    llama_pos next_pos = static_cast<llama_pos>(tokens.size());

    if (ok) {
        for (int i = 0; i < limit; ++i) {
            if (cancelled.load()) {
                out.clear();
                ok = false;
                break;
            }
            llama_token token = llama_sampler_sample(sampler, ctx, -1);
            if (llama_vocab_is_eog(vocab, token)) break;

            char buf[512];
            int32_t size = llama_token_to_piece(vocab, token, buf, sizeof(buf), 0, false);
            std::string piece;
            if (size < 0) {
                int32_t need = -size;
                piece.resize(static_cast<size_t>(need));
                size = llama_token_to_piece(vocab, token, piece.data(), need, 0, false);
                if (size < 0) {
                    out.clear();
                    ok = false;
                    break;
                }
                piece.resize(static_cast<size_t>(size));
            } else {
                piece.assign(buf, static_cast<size_t>(size));
            }

            out.append(piece);
            ++generated_count;

            if (on_chunk) {
                stream_buf.append(piece);
                size_t valid_len = valid_utf8_prefix_len(stream_buf);
                if (valid_len > 0) {
                    jbyteArray chunk = result(env, stream_buf.substr(0, valid_len));
                    if (chunk) {
                        env->CallVoidMethod(callback, on_chunk, chunk);
                        env->DeleteLocalRef(chunk);
                    }
                    if (env->ExceptionCheck()) {
                        env->ExceptionClear();
                    }
                    stream_buf.erase(0, valid_len);
                }
            }

            if (i + 1 < limit) {
                llama_batch_ext_clear(batch);
                int32_t idx = llama_batch_ext_add_token(batch, 0, token);
                if (idx < 0) { ok = false; out.clear(); break; }
                llama_batch_ext_set_pos(batch, idx, &next_pos);
                llama_batch_ext_set_output_logits(batch, idx, true);
                if (llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch) != 0) {
                    ok = false;
                    out.clear();
                    break;
                }
                committed.push_back(token);
                ++next_pos;
            }
        }
    }

    if (ok && !cancelled.load()) {
        cached_tokens = std::move(committed);
    } else {
        llama_memory_clear(mem, false);
        cached_tokens.clear();
    }

    const auto elapsed = std::chrono::duration_cast<std::chrono::milliseconds>(
        std::chrono::steady_clock::now() - t_start).count();
    last_tokens_generated.store(generated_count);
    last_elapsed_ms.store(std::max(1LL, static_cast<long long>(elapsed)));

    llama_batch_ext_free(batch);
    llama_sampler_free(sampler);
    return result(env, out);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_dev_relay_Models_generate(JNIEnv *env, jobject, jbyteArray path, jbyteArray input, jint limit, jbyteArray grammar) {
    return run_generate(env, path, input, limit, grammar, nullptr);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_dev_relay_Models_generateStream(JNIEnv *env, jobject, jbyteArray path, jbyteArray input, jint limit, jbyteArray grammar, jobject callback) {
    return run_generate(env, path, input, limit, grammar, callback);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_dev_relay_Models_transcribe(JNIEnv *env, jobject, jbyteArray path, jfloatArray samples) {
    std::lock_guard<std::mutex> lock(gate);
    cancelled.store(false);
    if (!keep_both_models_in_ram()) {
        free_llm();
    }

    const std::string speech_path = bytes(env, path);
    if (speech_path.empty() || !samples) return nullptr;
    if (speech && loaded_speech_path != speech_path) {
        free_whisper();
    }
    if (!speech) {
        auto cfg = whisper_context_default_params();
        cfg.use_gpu = false;
        speech = whisper_init_from_file_with_params(speech_path.c_str(), cfg);
        if (!speech) return nullptr;
        loaded_speech_path = speech_path;
    }

    auto p = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    p.language = "auto";
    p.n_threads = decode_threads();
    p.no_context = true;
    p.print_progress = p.print_realtime = p.print_timestamps = p.print_special = false;
    p.abort_callback = [](void *) { return cancelled.load(); };

    std::vector<float> pcm(static_cast<size_t>(env->GetArrayLength(samples)));
    if (pcm.empty()) return nullptr;
    env->GetFloatArrayRegion(samples, 0, static_cast<jsize>(pcm.size()), pcm.data());

    if (whisper_full(speech, p, pcm.data(), static_cast<int>(pcm.size())) != 0 || cancelled.load()) {
        return nullptr;
    }

    std::string text;
    for (int i = 0; i < whisper_full_n_segments(speech); ++i) {
        text += whisper_full_get_segment_text(speech, i);
    }
    return result(env, text);
}
