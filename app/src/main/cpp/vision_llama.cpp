#include <jni.h>
#include <llama.h>
#include <algorithm>
#include <atomic>
#include <memory>
#include <mutex>
#include <stdexcept>
#include <string>
#include <vector>
static std::mutex model_lock;
static std::atomic<bool> cancelled{false};
static llama_model *model=nullptr;
static std::once_flag backend_once;
static void error(JNIEnv *env,const char *msg){if(!env->ExceptionCheck())env->ThrowNew(env->FindClass("java/io/IOException"),msg);}
static std::string bytes(JNIEnv *env,jbyteArray a){if(!a)throw std::runtime_error("Missing input");std::string s(env->GetArrayLength(a),'\0');env->GetByteArrayRegion(a,0,s.size(),reinterpret_cast<jbyte*>(s.data()));if(env->ExceptionCheck())throw std::runtime_error("JNI input failed");return s;}
static bool abort_decode(void*){return cancelled.load();}
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeLlama_nLoad(JNIEnv *env,jclass,jbyteArray path,jboolean streamed){
 try{std::lock_guard<std::mutex> lock(model_lock);std::call_once(backend_once,[]{llama_backend_init();});if(model){llama_model_free(model);model=nullptr;}auto p=llama_model_default_params();p.n_gpu_layers=0;p.use_mmap=true;if(streamed){p.use_extra_bufts=false;p.use_mlock=false;}std::string file=bytes(env,path);model=llama_model_load_from_file(file.c_str(),p);if(!model)throw std::runtime_error("Unable to load GGUF model");}catch(const std::exception&e){error(env,e.what());}}
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeLlama_nUnload(JNIEnv*,jclass){std::lock_guard<std::mutex> lock(model_lock);if(model){llama_model_free(model);model=nullptr;}}
/* 05.17: text generated so far; separate lock so the UI can poll it while nGenerate holds model_lock. */
static std::mutex partial_lock;static std::string partial_text;
static void partial_set(const std::string&v){std::lock_guard<std::mutex> l(partial_lock);partial_text=v;}
extern "C" JNIEXPORT jbyteArray JNICALL Java_dev_vision_mobile_NativeLlama_nPartial(JNIEnv *env,jclass){std::string copy;{std::lock_guard<std::mutex> l(partial_lock);copy=partial_text;}jbyteArray out=env->NewByteArray(copy.size());if(out)env->SetByteArrayRegion(out,0,copy.size(),reinterpret_cast<const jbyte*>(copy.data()));return out;}
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeLlama_nPrepare(JNIEnv*,jclass){cancelled=false;partial_set("");}
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeLlama_nCancel(JNIEnv*,jclass){cancelled=true;}
extern "C" JNIEXPORT jbyteArray JNICALL Java_dev_vision_mobile_NativeLlama_nGenerate(JNIEnv *env,jclass,jbyteArray input,jbyteArray prefill,jint context,jint limit,jint threads){
 try{std::lock_guard<std::mutex> lock(model_lock);if(!model)throw std::runtime_error("No model loaded");if(context<512||context>8192||limit<32||limit>2048||limit>=context||threads<1||threads>8)throw std::runtime_error("Invalid inference limits");
 auto check=[](){if(cancelled.load())throw std::runtime_error("Local generation cancelled");};check();
 std::string prompt=bytes(env,input);const char *tmpl=llama_model_chat_template(model,nullptr);if(!tmpl)throw std::runtime_error("Model chat template unavailable");llama_chat_message msg{"user",prompt.c_str()};
 int len=llama_chat_apply_template(tmpl,&msg,1,true,nullptr,0);if(len<=0||len>1000000)throw std::runtime_error("Chat template failed");std::vector<char> formatted(len+1);int written=llama_chat_apply_template(tmpl,&msg,1,true,formatted.data(),formatted.size());if(written!=len)throw std::runtime_error("Chat template length mismatch");
 /* Optional start of the assistant turn (e.g. an empty <think></think> block that switches reasoning off for Qwen3-family models). */std::string text(formatted.data(),len);if(prefill)text+=bytes(env,prefill);len=(int)text.size();
 auto vocab=llama_model_get_vocab(model);int count=-llama_tokenize(vocab,text.data(),len,nullptr,0,true,true);if(count<=0||count+limit>context)throw std::runtime_error("Prompt exceeds context budget; reduce references or increase context");std::vector<llama_token> tokens(count);if(llama_tokenize(vocab,text.data(),len,tokens.data(),count,true,true)!=count)throw std::runtime_error("Tokenization failed");
 /* KV cache sized to this call (prompt + reply, rounded up to 256, at least 512), never above the context setting: short prompts use less RAM. */int need=((count+limit+255)/256)*256;if(need<512)need=512;if(need>context)need=context;auto params=llama_context_default_params();params.n_ctx=need;params.n_batch=256;params.n_ubatch=128;params.n_threads=threads;params.n_threads_batch=threads;params.abort_callback=abort_decode;params.abort_callback_data=nullptr;
 std::unique_ptr<llama_context,decltype(&llama_free)> ctx(llama_init_from_model(model,params),llama_free);if(!ctx)throw std::runtime_error("Unable to allocate context");
 std::unique_ptr<llama_sampler,decltype(&llama_sampler_free)> sampler(llama_sampler_init_greedy(),llama_sampler_free);if(!sampler)throw std::runtime_error("Sampler allocation failed");
 for(int offset=0;offset<count;){check();int chunk=std::min(256,count-offset);if(llama_decode(ctx.get(),llama_batch_get_one(tokens.data()+offset,chunk))!=0){check();throw std::runtime_error("Prompt decode failed");}offset+=chunk;}
 std::string response;int generated=0;bool finished=false;partial_set("");
 for(;generated<limit;){check();llama_token token=llama_sampler_sample(sampler.get(),ctx.get(),-1);if(llama_vocab_is_eog(vocab,token)){finished=true;break;}char small[256];int n=llama_token_to_piece(vocab,token,small,sizeof(small),0,false);if(n<0){std::vector<char> large(-n);n=llama_token_to_piece(vocab,token,large.data(),large.size(),0,false);if(n<0)throw std::runtime_error("Token conversion failed");response.append(large.data(),n);}else response.append(small,n);++generated;partial_set(response);if(llama_decode(ctx.get(),llama_batch_get_one(&token,1))!=0){check();throw std::runtime_error("Generation decode failed");}}
 check();/* 05.20: return partial output with an explicit flag; Java decides (chat shows it, edits refuse it) */std::string result=std::to_string(generated)+" "+(finished?"1":"0")+"\n"+response;jbyteArray out=env->NewByteArray(result.size());if(out)env->SetByteArrayRegion(out,0,result.size(),reinterpret_cast<const jbyte*>(result.data()));return out;
 }catch(const std::exception&e){error(env,e.what());return nullptr;}}
