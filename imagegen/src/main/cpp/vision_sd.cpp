// Image generation bridge: stable-diffusion.cpp (pinned) for dev.vision.mobile.NativeImage.
// One context at a time; generation is cancellable and reports real sampling progress.
#include <jni.h>
#include <atomic>
#include <mutex>
#include <string>
#include <vector>
#include <cstring>
#include "stable-diffusion.h"

static std::mutex ctx_lock;
static sd_ctx_t* ctx = nullptr;
static std::atomic<int> prog_step{0}, prog_steps{0};
static std::string last_error;

static void on_progress(int step, int steps, float, void*) { prog_step = step; prog_steps = steps; }
static std::string str(JNIEnv* env, jstring s) { if (!s) return ""; const char* c = env->GetStringUTFChars(s, nullptr); std::string r(c ? c : ""); if (c) env->ReleaseStringUTFChars(s, c); return r; }
static bool low_memory = false;
static bool ok(sd_status_t st) { if (st == SD_STATUS_OK) return true; const char* e = sd_get_last_error(); last_error = e && *e ? e : "image engine error"; return false; }

// keys/values are context options (model_path, diffusion_model_path, t5xxl_path, vae_path), already allow-listed in Java.
// maxRamGiB > 0 caps resident weights: sd.cpp then frees idle components (e.g. the text encoder after encoding) and
// reloads them from their files when needed.
extern "C" JNIEXPORT jboolean JNICALL Java_dev_vision_mobile_NativeImage_nLoadParts(JNIEnv* env, jclass, jobjectArray keys, jobjectArray values, jint threads, jint maxRamGiB) {
  std::lock_guard<std::mutex> lock(ctx_lock);
  if (ctx) { sd_ctx_free(ctx); ctx = nullptr; }
  sd_set_progress_callback(on_progress, nullptr);
  jsize n = keys ? env->GetArrayLength(keys) : 0;
  if (n <= 0 || !values || env->GetArrayLength(values) != n) { last_error = "no model files"; return JNI_FALSE; }
  sd_ctx_opt_t* opt = sd_ctx_opt_create();
  if (!opt) { last_error = "out of memory"; return JNI_FALSE; }
  bool good = ok(sd_opt_set_int(opt, "n_threads", threads));
  for (jsize i = 0; good && i < n; ++i) {
    jstring k = (jstring)env->GetObjectArrayElement(keys, i), v = (jstring)env->GetObjectArrayElement(values, i);
    std::string ks = str(env, k), vs = str(env, v);
    env->DeleteLocalRef(k); env->DeleteLocalRef(v);
    good = ok(sd_opt_set_string(opt, ks.c_str(), vs.c_str()));
  }
  // Low-memory mode (maxRamGiB > 0): weights are memory-mapped from the model file (the OS can drop and re-read those
  // pages instead of the app holding a copy), lighter flash attention, idle components freed, and the picture decoded
  // in tiles (see low_memory below).
  // maxRamGiB == -1 is lean mode: the same mapping, flash attention and tiles but no cap. A cap smaller than weights plus
  // working memory makes sd.cpp stream weights from storage in segments at every step (an SD 1.5 picture took 19+ min
  // on a phone that way), so the cap is only for models that cannot fit at all (video).
  low_memory = maxRamGiB != 0;
  if (good && maxRamGiB > 0) good = ok(sd_opt_set_string(opt, "max_ram", std::to_string(maxRamGiB).c_str()));
  if (good && low_memory) good = ok(sd_opt_set_bool(opt, "enable_mmap", true)) && ok(sd_opt_set_bool(opt, "diffusion_flash_attn", true));
  if (good) good = ok(sd_ctx_create(opt, &ctx));
  sd_opt_free(opt);
  if (!good) { if (ctx) { sd_ctx_free(ctx); ctx = nullptr; } return JNI_FALSE; }
  if (!sd_ctx_supports_image_generation(ctx) && !sd_ctx_supports_video_generation(ctx)) { last_error = "this model cannot generate images or video"; sd_ctx_free(ctx); ctx = nullptr; return JNI_FALSE; }
  return JNI_TRUE;
}
extern "C" JNIEXPORT jboolean JNICALL Java_dev_vision_mobile_NativeImage_nSupportsVideo(JNIEnv*, jclass) { std::lock_guard<std::mutex> lock(ctx_lock); return ctx && sd_ctx_supports_video_generation(ctx) ? JNI_TRUE : JNI_FALSE; }

// Text-to-video. Returns frames*width*height ARGB pixels (frame-major) or null; see nError.
extern "C" JNIEXPORT jintArray JNICALL Java_dev_vision_mobile_NativeImage_nGenerateVideo(JNIEnv* env, jclass, jstring prompt, jstring negative, jint width, jint height, jint frames, jint steps, jfloat cfg, jlong seed, jstring method, jfloat flowShift, jint fps) {
  std::lock_guard<std::mutex> lock(ctx_lock);
  if (!ctx) { last_error = "load a video model first"; return nullptr; }
  if (!sd_ctx_supports_video_generation(ctx)) { last_error = "this model cannot generate video"; return nullptr; }
  prog_step = 0; prog_steps = steps;
  sd_vid_gen_opt_t* opt = sd_vid_gen_opt_create();
  if (!opt) { last_error = "out of memory"; return nullptr; }
  std::string pr = str(env, prompt), ng = str(env, negative), me = str(env, method);
  bool good = ok(sd_opt_set_string(opt, "prompt", pr.c_str())) && (ng.empty() || ok(sd_opt_set_string(opt, "negative_prompt", ng.c_str())))
   && ok(sd_opt_set_int(opt, "width", width)) && ok(sd_opt_set_int(opt, "height", height)) && ok(sd_opt_set_int(opt, "seed", seed))
   && ok(sd_opt_set_int(opt, "video_frames", frames)) && ok(sd_opt_set_int(opt, "fps", fps))
   && ok(sd_opt_set_int(opt, "sample.steps", steps)) && ok(sd_opt_set_float(opt, "sample.guidance.txt_cfg", cfg))
   && (flowShift <= 0 || ok(sd_opt_set_float(opt, "sample.flow_shift", flowShift)))
   && (me.empty() || ok(sd_opt_set_string(opt, "sample.method", me.c_str())))
   && (!low_memory || ok(sd_opt_set_bool(opt, "vae_tiling.enabled", true)));
  sd_result_t* result = nullptr;
  if (good) good = ok(sd_generate_video(ctx, opt, &result));
  sd_opt_free(opt);
  jintArray out = nullptr;
  const sd_video_t* vid = good && result ? sd_result_get_video(result) : nullptr;
  if (vid && vid->data) {
    const sd_tensor_t* t = vid->data;
    int c = (int)sd_tensor_dim(t, 0), w = (int)sd_tensor_dim(t, 1), h = (int)sd_tensor_dim(t, 2), f = (int)sd_tensor_dim(t, 3);
    if (sd_tensor_type(t) == SD_TENSOR_U8 && sd_tensor_rank(t) == 4 && c >= 1 && c <= 4 && w == width && h == height && f >= 1) {
      const uint8_t* d = (const uint8_t*)sd_tensor_data(t);
      size_t plane = (size_t)w * h;
      std::vector<jint> px(plane * f);
      for (size_t i = 0; i < px.size(); ++i) {
        const uint8_t* q = d + i * c; uint8_t r = q[0], g = c >= 3 ? q[1] : q[0], b = c >= 3 ? q[2] : q[0];
        px[i] = (jint)(0xFF000000u | ((uint32_t)r << 16) | ((uint32_t)g << 8) | b);
      }
      out = env->NewIntArray((jsize)px.size());
      if (out) env->SetIntArrayRegion(out, 0, (jsize)px.size(), px.data());
      else last_error = "out of memory";
    } else last_error = "unexpected video format from engine";
  } else if (good) last_error = "no video produced";
  if (result) sd_result_free(result);
  return out;
}

// Returns ARGB pixels (width*height) or null; see nError.
extern "C" JNIEXPORT jintArray JNICALL Java_dev_vision_mobile_NativeImage_nGenerate(JNIEnv* env, jclass, jstring prompt, jstring negative, jint width, jint height, jint steps, jfloat cfg, jlong seed, jstring method, jintArray init, jfloat strength, jstring lora) {
  std::lock_guard<std::mutex> lock(ctx_lock);
  if (!ctx) { last_error = "load an image model first"; return nullptr; }
  prog_step = 0; prog_steps = steps;
  sd_img_gen_opt_t* opt = sd_img_gen_opt_create();
  if (!opt) { last_error = "out of memory"; return nullptr; }
  std::string pr = str(env, prompt), ng = str(env, negative), me = str(env, method);
  bool good = ok(sd_opt_set_string(opt, "prompt", pr.c_str())) && (ng.empty() || ok(sd_opt_set_string(opt, "negative_prompt", ng.c_str())))
   && ok(sd_opt_set_int(opt, "width", width)) && ok(sd_opt_set_int(opt, "height", height)) && ok(sd_opt_set_int(opt, "seed", seed))
   && ok(sd_opt_set_int(opt, "sample.steps", steps)) && ok(sd_opt_set_float(opt, "sample.guidance.txt_cfg", cfg))
   && (me.empty() || ok(sd_opt_set_string(opt, "sample.method", me.c_str())))
   && (!low_memory || ok(sd_opt_set_bool(opt, "vae_tiling.enabled", true)));
  std::string lo = lora ? str(env, lora) : std::string();
  if (good && !lo.empty()) { sd_lora_t l{false, 1.0f, lo.c_str()}; good = ok(sd_opt_set_loras(opt, "loras", &l, 1)); }
  sd_tensor_t* init_t = nullptr;
  if (good && init) {
    jsize n = env->GetArrayLength(init);
    if (n != width * height) { last_error = "init image size mismatch"; good = false; }
    else {
      std::vector<jint> px((size_t)n); env->GetIntArrayRegion(init, 0, n, px.data());
      std::vector<uint8_t> rgb((size_t)n * 3);
      for (size_t i = 0; i < px.size(); ++i) { uint32_t v = (uint32_t)px[i]; rgb[i*3] = (v >> 16) & 255; rgb[i*3+1] = (v >> 8) & 255; rgb[i*3+2] = v & 255; }
      int64_t shape[3] = {3, width, height};
      init_t = sd_tensor_create(SD_TENSOR_U8, 3, shape, rgb.data(), rgb.size());
      good = init_t && ok(sd_opt_set_tensor(opt, "init_image", init_t)) && ok(sd_opt_set_float(opt, "strength", strength));
      if (!init_t) last_error = "out of memory";
    }
  }
  sd_result_t* result = nullptr;
  if (good) good = ok(sd_generate_image(ctx, opt, &result));
  sd_opt_free(opt);
  if (init_t) sd_tensor_free(init_t);
  jintArray out = nullptr;
  if (good && result && sd_result_get_image_count(result) > 0) {
    const sd_tensor_t* img = sd_result_get_image(result, 0);
    int c = (int)sd_tensor_dim(img, 0), w = (int)sd_tensor_dim(img, 1), h = (int)sd_tensor_dim(img, 2);
    if (sd_tensor_type(img) == SD_TENSOR_U8 && sd_tensor_rank(img) == 3 && c >= 1 && c <= 4 && w == width && h == height) {
      const uint8_t* d = (const uint8_t*)sd_tensor_data(img);
      std::vector<jint> px((size_t)w * h);
      for (size_t i = 0; i < px.size(); ++i) {
        const uint8_t* q = d + i * c; uint8_t r = q[0], g = c >= 3 ? q[1] : q[0], b = c >= 3 ? q[2] : q[0];
        px[i] = (jint)(0xFF000000u | ((uint32_t)r << 16) | ((uint32_t)g << 8) | b);
      }
      out = env->NewIntArray((jsize)px.size());
      if (out) env->SetIntArrayRegion(out, 0, (jsize)px.size(), px.data());
    } else last_error = "unexpected image format from engine";
  } else if (good) last_error = "no image produced";
  if (result) sd_result_free(result);
  return out;
}

extern "C" JNIEXPORT jint JNICALL Java_dev_vision_mobile_NativeImage_nProgress(JNIEnv*, jclass) { int s = prog_steps.load(); return s <= 0 ? -1 : (jint)(prog_step.load() * 1000 / s); }
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeImage_nCancel(JNIEnv*, jclass) { sd_ctx_t* c = ctx; if (c) sd_cancel_generation(c, SD_CANCEL_ALL); }
extern "C" JNIEXPORT void JNICALL Java_dev_vision_mobile_NativeImage_nUnload(JNIEnv*, jclass) { std::lock_guard<std::mutex> lock(ctx_lock); if (ctx) { sd_ctx_free(ctx); ctx = nullptr; } }
extern "C" JNIEXPORT jstring JNICALL Java_dev_vision_mobile_NativeImage_nError(JNIEnv* env, jclass) { return env->NewStringUTF(last_error.c_str()); }
