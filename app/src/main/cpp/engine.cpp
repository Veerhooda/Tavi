#include <jni.h>
#include <string>
#include <vector>
#include <mutex>
#include <atomic>
#include "llama.h"
#include "whisper.h"

static std::mutex gate;
static std::atomic<bool> cancelled(false);
extern "C" JNIEXPORT void JNICALL Java_dev_relay_Models_cancel(JNIEnv*, jobject) {
    cancelled.store(true);
}

static llama_model *model = nullptr;
static whisper_context *speech = nullptr;

static std::string bytes(JNIEnv *env, jbyteArray src) {
    std::string s(env->GetArrayLength(src), 0);
    env->GetByteArrayRegion(src,0,s.size(),reinterpret_cast<jbyte*>(s.data()));
    return s;
}
static jbyteArray result(JNIEnv *env, const std::string &s) {
    auto a = env->NewByteArray(s.size());
    if (a) env->SetByteArrayRegion(a,0,s.size(),reinterpret_cast<const jbyte*>(s.data()));
    return a;
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_dev_relay_Models_generate(JNIEnv *env, jobject, jbyteArray path, jbyteArray input, jint limit, jbyteArray grammar) {
    std::lock_guard lock(gate);
    cancelled.store(false);
    if (speech) { whisper_free(speech); speech=nullptr; }
    if (!model) {
        llama_backend_init();
        auto p = llama_model_default_params();
        p.n_gpu_layers = 0;
        model = llama_model_load_from_file(bytes(env,path).c_str(), p);
    }
    if (!model) return nullptr;
    auto text = bytes(env,input);
    auto vocab = llama_model_get_vocab(model);
    std::vector<llama_token> tokens(3584);
    int n = llama_tokenize(vocab,text.data(),text.size(),tokens.data(),tokens.size(),true,true);
    if (n < 1) return nullptr;
    auto params = llama_context_default_params();
    params.abort_callback=[](void*){return cancelled.load();};
    params.n_ctx=n+limit+32; params.n_batch=n; params.n_ubatch=128; params.n_threads=4; params.n_threads_batch=4;
    auto ctx=llama_init_from_model(model,params);
    if (!ctx) return nullptr;
    auto sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (grammar) {
        auto constraint = llama_sampler_init_grammar(vocab, bytes(env,grammar).c_str(), "root");
        if (!constraint) { llama_sampler_free(sampler); llama_free(ctx); return nullptr; }
        llama_sampler_chain_add(sampler,constraint);
    }
    llama_sampler_chain_add(sampler,llama_sampler_init_greedy());
    std::string out;
    auto batch=llama_batch_get_one(tokens.data(),n);
    llama_token token;
    for (int i=0;i<limit;i++){
        if (llama_decode(ctx,batch)!=0) { out.clear(); break; }
        token=llama_sampler_sample(sampler,ctx,-1);
        if (llama_vocab_is_eog(vocab,token)) break;
        char buf[512];
        int size=llama_token_to_piece(vocab,token,buf,sizeof(buf),0,false);
        if (size<0) { out.clear(); break; }
        out.append(buf,size);
        batch=llama_batch_get_one(&token,1);
    }
    llama_sampler_free(sampler);
    llama_free(ctx);
    return result(env,out);
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_dev_relay_Models_transcribe(JNIEnv *env,jobject,jbyteArray path,jfloatArray samples){
    std::lock_guard lock(gate);
    if(model){llama_model_free(model);model=nullptr;}
    if(!speech){
        auto cfg=whisper_context_default_params();
        cfg.use_gpu=false;
        speech=whisper_init_from_file_with_params(bytes(env,path).c_str(),cfg);
    }
    if(!speech) return nullptr;
    auto p=whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    p.language="auto"; p.n_threads=4; p.no_context=true;
    p.print_progress=p.print_realtime=p.print_timestamps=p.print_special=false;
    std::vector<float> pcm(env->GetArrayLength(samples));
    env->GetFloatArrayRegion(samples,0,pcm.size(),pcm.data());
    if(whisper_full(speech,p,pcm.data(),pcm.size())!=0) return nullptr;
    std::string text;
    for(int i=0;i<whisper_full_n_segments(speech);++i)
        text+=whisper_full_get_segment_text(speech,i);
    return result(env,text);
}
