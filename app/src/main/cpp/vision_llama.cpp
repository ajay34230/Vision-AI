#include <jni.h>
#include <llama.h>
#include <ggml-backend.h>
#include <ggml-cpu.h>
#include <ggml-rpc.h>
#include <algorithm>
#include <atomic>
#include <map>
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
/* Registered RPC endpoints (workers) stay registered for the life of the process: ggml has no unregister call. */
static std::map<std::string,ggml_backend_reg_t> rpc_registered;
static void load_model(const std::string&file,bool streamed,const std::vector<std::string>&endpoints,const std::vector<float>&split,int ngl,bool keep_io_local){
 std::lock_guard<std::mutex> lock(model_lock);std::call_once(backend_once,[]{llama_backend_init();});if(model){llama_model_free(model);model=nullptr;}
 auto p=llama_model_default_params();p.n_gpu_layers=0;p.load_mode=LLAMA_LOAD_MODE_MMAP;if(streamed){p.use_extra_bufts=false;}
 std::vector<ggml_backend_dev_t> devs;std::vector<float> weights(llama_max_devices(),0.0f);std::vector<llama_model_tensor_buft_override> overrides;
 if(!endpoints.empty()){
  /* Cluster master: each worker is one RPC device. Only the devices named here are used (never a stray local GPU). */
  for(const auto&ep:endpoints){ggml_backend_reg_t reg;auto it=rpc_registered.find(ep);if(it!=rpc_registered.end())reg=it->second;else{reg=ggml_backend_rpc_add_server(ep.c_str());if(!reg)throw std::runtime_error("Cannot reach worker "+ep);ggml_backend_register(reg);rpc_registered[ep]=reg;}
   if(ggml_backend_reg_dev_count(reg)<1)throw std::runtime_error("Worker "+ep+" offers no device");devs.push_back(ggml_backend_reg_dev_get(reg,0));}
  if(devs.size()!=endpoints.size())throw std::runtime_error("A worker did not answer; check it is on and on the same Wi-Fi");
  if(devs.size()>llama_max_devices())throw std::runtime_error("Too many workers");
  devs.push_back(nullptr);p.devices=devs.data();p.n_gpu_layers=ngl;
  if(split.size()==devs.size()-1){for(size_t i=0;i<split.size();i++)weights[i]=split[i];p.tensor_split=weights.data();}
  if(keep_io_local){overrides.push_back({"^(output|output_norm|token_embd)[.]weight$",ggml_backend_cpu_buffer_type()});overrides.push_back({nullptr,nullptr});p.tensor_buft_overrides=overrides.data();}
 }
 model=llama_model_load_from_file(file.c_str(),p);if(!model)throw std::runtime_error(endpoints.empty()?"Unable to load GGUF model":"Unable to load the model across the workers (a worker may have too little free memory, or dropped)");}
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeLlama_nLoad(JNIEnv *env,jclass,jbyteArray path,jboolean streamed){
 try{load_model(bytes(env,path),streamed,{},{},0,false);}catch(const std::exception&e){error(env,e.what());}}
/* Cluster master: worker endpoints ("192.168.1.20:50052"), one tensor-split weight per worker, number of layers to offload, keep output/token_embd on this device. */
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeLlama_nLoadCluster(JNIEnv *env,jclass,jbyteArray path,jobjectArray endpoints,jfloatArray split,jint ngl,jboolean keepIo){
 try{if(!endpoints)throw std::runtime_error("Missing workers");std::vector<std::string> eps;jsize n=env->GetArrayLength(endpoints);if(n<1||n>8)throw std::runtime_error("Use 1 to 8 workers");for(jsize i=0;i<n;i++){jbyteArray b=(jbyteArray)env->GetObjectArrayElement(endpoints,i);eps.push_back(bytes(env,b));env->DeleteLocalRef(b);}
  std::vector<float> sp;if(split){jsize m=env->GetArrayLength(split);sp.resize(m);env->GetFloatArrayRegion(split,0,m,sp.data());}
  if(ngl<1||ngl>1000)throw std::runtime_error("Invalid layer count");load_model(bytes(env,path),false,eps,sp,ngl,keepIo);}catch(const std::exception&e){error(env,e.what());}}
/* Cluster worker: serves ggml-rpc (RPC_PROTO 7.0.0) on endpoint "host:port". Blocks until the process ends; ggml has no stop call, so the caller runs this in its own process and stops it by ending that process. */
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeRpc_nServe(JNIEnv *env,jclass,jbyteArray endpoint,jint threads){
 try{std::call_once(backend_once,[]{llama_backend_init();});std::string ep=bytes(env,endpoint);if(threads<1||threads>16)throw std::runtime_error("Invalid thread count");
  ggml_backend_dev_t cpu=ggml_backend_dev_by_type(GGML_BACKEND_DEVICE_TYPE_CPU);if(!cpu)throw std::runtime_error("No CPU backend");
  ggml_backend_rpc_start_server(ep.c_str(),nullptr,(size_t)threads,1,&cpu);}catch(const std::exception&e){error(env,e.what());}}
extern "C" JNIEXPORT jint JNICALL Java_dev_vision_mobile_NativeRpc_nProtocol(JNIEnv*,jclass){return RPC_PROTO_MAJOR_VERSION*10000+RPC_PROTO_MINOR_VERSION*100+RPC_PROTO_PATCH_VERSION;}
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeLlama_nUnload(JNIEnv*,jclass){std::lock_guard<std::mutex> lock(model_lock);if(model){llama_model_free(model);model=nullptr;}}
/* 05.17: text generated so far; separate lock so the UI can poll it while nGenerate holds model_lock. */
static std::mutex partial_lock;static std::string partial_text;
static void partial_set(const std::string&v){std::lock_guard<std::mutex> l(partial_lock);partial_text=v;}
extern "C" JNIEXPORT jbyteArray JNICALL Java_dev_vision_mobile_NativeLlama_nPartial(JNIEnv *env,jclass){std::string copy;{std::lock_guard<std::mutex> l(partial_lock);copy=partial_text;}jbyteArray out=env->NewByteArray(copy.size());if(out)env->SetByteArrayRegion(out,0,copy.size(),reinterpret_cast<const jbyte*>(copy.data()));return out;}
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeLlama_nPrepare(JNIEnv*,jclass){cancelled=false;partial_set("");}
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeLlama_nCancel(JNIEnv*,jclass){cancelled=true;}
/*
 * One generation over a whole conversation (role/content pairs, formatted with the model's own chat template).
 * temperature <= 0: greedy (agents and code edits need the same answer every time).
 * temperature > 0: chat sampling — repetition penalty, top-k 40, top-p 0.95, min-p 0.05, temperature, random seed —
 * because greedy decoding makes small models repeat themselves and drift off topic.
 */
static jbyteArray run(JNIEnv *env,const std::vector<std::string>&parts,jbyteArray prefill,jint context,jint limit,jint threads,float temperature){
 std::lock_guard<std::mutex> lock(model_lock);if(!model)throw std::runtime_error("No model loaded");if(context<512||context>65536||limit<32||limit>32768||limit>=context||threads<1||threads>8)throw std::runtime_error("Invalid inference limits");
 if(parts.empty()||parts.size()%2!=0||parts.size()>256)throw std::runtime_error("Invalid conversation");
 auto check=[](){if(cancelled.load())throw std::runtime_error("Local generation cancelled");};check();
 /* Never beyond what the model was trained for (e.g. 32k for Qwen2.5-Coder, LFM2, Gemma 3 1B). */int trained=llama_model_n_ctx_train(model);if(trained>=512&&context>trained)context=trained;if(limit>=context)limit=context/2;
 const char *tmpl=llama_model_chat_template(model,nullptr);if(!tmpl)throw std::runtime_error("Model chat template unavailable");
 std::vector<llama_chat_message> msgs;for(size_t i=0;i<parts.size();i+=2){const std::string&r=parts[i];if(r!="system"&&r!="user"&&r!="assistant")throw std::runtime_error("Invalid chat role");msgs.push_back({parts[i].c_str(),parts[i+1].c_str()});}
 int len=llama_chat_apply_template(tmpl,msgs.data(),msgs.size(),true,nullptr,0);if(len<=0||len>1000000)throw std::runtime_error("Chat template failed");std::vector<char> formatted(len+1);int written=llama_chat_apply_template(tmpl,msgs.data(),msgs.size(),true,formatted.data(),formatted.size());if(written!=len)throw std::runtime_error("Chat template length mismatch");
 /* Optional start of the assistant turn (e.g. an empty <think></think> block that switches reasoning off for Qwen3-family models). */std::string text(formatted.data(),len);if(prefill)text+=bytes(env,prefill);len=(int)text.size();
 auto vocab=llama_model_get_vocab(model);int count=-llama_tokenize(vocab,text.data(),len,nullptr,0,true,true);/* Chat: a long reply limit shrinks to the room left instead of failing (agents keep the strict rule). */if(temperature>0.0f&&count>0&&count+limit>context&&context-count>=256)limit=context-count;if(count<=0||count+limit>context)throw std::runtime_error(("Prompt ("+std::to_string(count)+" tokens) plus reply exceeds the "+std::to_string(context)+"-token context; start a new chat, remove attachments or increase context").c_str());std::vector<llama_token> tokens(count);if(llama_tokenize(vocab,text.data(),len,tokens.data(),count,true,true)!=count)throw std::runtime_error("Tokenization failed");
 /* KV cache sized to this call (prompt + reply, rounded up to 256, at least 512), never above the context setting: short prompts use less RAM. */int need=((count+limit+255)/256)*256;if(need<512)need=512;if(need>context)need=context;auto params=llama_context_default_params();params.n_ctx=need;params.n_batch=256;params.n_ubatch=128;params.n_threads=threads;params.n_threads_batch=threads;params.abort_callback=abort_decode;params.abort_callback_data=nullptr;
 /* Long contexts: 8-bit K/V cache (about half the RAM of f16; needs flash attention, which the CPU backend has). */if(need>8192){params.flash_attn_type=LLAMA_FLASH_ATTN_TYPE_ENABLED;params.type_k=GGML_TYPE_Q8_0;params.type_v=GGML_TYPE_Q8_0;}
 std::unique_ptr<llama_context,decltype(&llama_free)> ctx(llama_init_from_model(model,params),llama_free);if(!ctx)throw std::runtime_error("Unable to allocate context");
 std::unique_ptr<llama_sampler,decltype(&llama_sampler_free)> sampler(llama_sampler_chain_init(llama_sampler_chain_default_params()),llama_sampler_free);if(!sampler)throw std::runtime_error("Sampler allocation failed");
 if(temperature>0){llama_sampler_chain_add(sampler.get(),llama_sampler_init_penalties(llama_vocab_n_tokens(vocab),64,1.1f,0.0f,0.0f));llama_sampler_chain_add(sampler.get(),llama_sampler_init_top_k(40));llama_sampler_chain_add(sampler.get(),llama_sampler_init_top_p(0.95f,1));llama_sampler_chain_add(sampler.get(),llama_sampler_init_min_p(0.05f,1));llama_sampler_chain_add(sampler.get(),llama_sampler_init_temp(temperature));llama_sampler_chain_add(sampler.get(),llama_sampler_init_dist(LLAMA_DEFAULT_SEED));}
 else llama_sampler_chain_add(sampler.get(),llama_sampler_init_greedy());
 /* llama_sampler_sample records each sampled token, so the penalty sees what the model wrote. */
 for(int offset=0;offset<count;){check();int chunk=std::min(256,count-offset);if(llama_decode(ctx.get(),llama_batch_get_one(tokens.data()+offset,chunk))!=0){check();throw std::runtime_error("Prompt decode failed");}offset+=chunk;}
 std::string response;int generated=0;bool finished=false;partial_set("");
 for(;generated<limit;){check();llama_token token=llama_sampler_sample(sampler.get(),ctx.get(),-1);if(llama_vocab_is_eog(vocab,token)){finished=true;break;}char small[256];int n=llama_token_to_piece(vocab,token,small,sizeof(small),0,false);if(n<0){std::vector<char> large(-n);n=llama_token_to_piece(vocab,token,large.data(),large.size(),0,false);if(n<0)throw std::runtime_error("Token conversion failed");response.append(large.data(),n);}else response.append(small,n);++generated;partial_set(response);if(llama_decode(ctx.get(),llama_batch_get_one(&token,1))!=0){check();throw std::runtime_error("Generation decode failed");}}
 check();/* 05.20: return partial output with an explicit flag; Java decides (chat shows it, edits refuse it) */std::string result=std::to_string(generated)+" "+(finished?"1":"0")+"\n"+response;jbyteArray out=env->NewByteArray(result.size());if(out)env->SetByteArrayRegion(out,0,result.size(),reinterpret_cast<const jbyte*>(result.data()));return out;
}
extern "C" JNIEXPORT jbyteArray JNICALL Java_dev_vision_mobile_NativeLlama_nGenerate(JNIEnv *env,jclass,jbyteArray input,jbyteArray prefill,jint context,jint limit,jint threads){
 try{return run(env,{std::string("user"),bytes(env,input)},prefill,context,limit,threads,0.0f);}catch(const std::exception&e){error(env,e.what());return nullptr;}}
/* Chat: alternating role, content byte arrays (UTF-8). */
extern "C" JNIEXPORT jbyteArray JNICALL Java_dev_vision_mobile_NativeLlama_nChat(JNIEnv *env,jclass,jobjectArray messages,jbyteArray prefill,jint context,jint limit,jint threads,jfloat temperature){
 try{if(!messages)throw std::runtime_error("Missing conversation");jsize n=env->GetArrayLength(messages);std::vector<std::string> parts;for(jsize i=0;i<n;i++){jbyteArray b=(jbyteArray)env->GetObjectArrayElement(messages,i);parts.push_back(bytes(env,b));env->DeleteLocalRef(b);}
 if(!(temperature>=0.0f&&temperature<=2.0f))throw std::runtime_error("Invalid temperature");return run(env,parts,prefill,context,limit,threads,temperature);}catch(const std::exception&e){error(env,e.what());return nullptr;}}
