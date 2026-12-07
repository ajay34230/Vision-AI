package dev.vision.mobile;
import java.io.*;import java.security.*;import java.util.*;import java.util.regex.*;
public final class ModelCatalog {
 public static final long GIB=1024L*1024*1024;
 public static final long MAX_CUSTOM_BYTES=16L*GIB;
 public static final class Entry {
  public final String id,file,page,download,sha256,license,quant;public final long bytes,minRam,minAvailable;
  public Entry(String id,String file,String page,String download,long bytes,long minRam,long minAvailable,String sha,String license){this(id,file,page,download,bytes,minRam,minAvailable,sha,license,"Q4_K_M");}
  public Entry(String id,String file,String page,String download,long bytes,long minRam,long minAvailable,String sha,String license,String quant){this.id=id;this.file=file;this.page=page;this.download=download;this.bytes=bytes;this.minRam=minRam;this.minAvailable=minAvailable;sha256=sha;this.license=license;this.quant=quant;}
 }
 private static final List<Entry> MODELS=Collections.unmodifiableList(Arrays.asList(
  new Entry("Qwen2.5-Coder-0.5B-Instruct-GGUF","qwen2.5-coder-0.5b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/resolve/ebb2015119c907b064c512bf053e945850b5875f/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",491_400_064L,3*GIB,GIB+GIB/2,"1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32","Apache-2.0","Q4_K_M"),
  new Entry("Qwen2.5-Coder-1.5B-Instruct-GGUF","qwen2.5-coder-1.5b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/f86cb2c1fa58255f8052cc32aeede1b7482d4361/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",1_117_320_768L,5*GIB,3*GIB,"cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046","Apache-2.0","Q4_K_M"),
  new Entry("Qwen2.5-Coder-3B-Instruct-GGUF","qwen2.5-coder-3b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF/resolve/f74adce6aa16316c625447af059dbebe4983757c/qwen2.5-coder-3b-instruct-q4_k_m.gguf",2_104_932_800L,8*GIB,4*GIB,"724fb256bec1ff062b2f65e4569e871ad2e95ab2a3989723d1769c54294730b7","Qwen Research","Q4_K_M"),
  new Entry("Qwen2.5-Coder-7B-Instruct-GGUF","qwen2.5-coder-7b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF/resolve/13fb94bfda8c8cf22497dc57b78f391a9acb426a/qwen2.5-coder-7b-instruct-q4_k_m.gguf",4_683_073_536L,12*GIB,7*GIB,"509287f78cb4d4cf6b3843734733b914b2c158e43e22a7f4bf5e963800894d3c","Apache-2.0","Q4_K_M"),
  new Entry("Qwen3.5-0.8B-Instruct-GGUF","qwen3.5-0.8b-q4_k_m.gguf","https://huggingface.co/unsloth/Qwen3.5-0.8B-GGUF","https://huggingface.co/unsloth/Qwen3.5-0.8B-GGUF/resolve/6ab461498e2023f6e3c1baea90a8f0fe38ab64d0/Qwen3.5-0.8B-Q4_K_M.gguf",532_517_120L,2*GIB,GIB,"bd258782e35f7f458f8aced1adc053e6e92e89bc735ba3be89d38a06121dc517","Apache-2.0","Q4_K_M"),
  new Entry("Qwen3.5-2B-Instruct-GGUF","qwen3.5-2b-q4_k_m.gguf","https://huggingface.co/unsloth/Qwen3.5-2B-GGUF","https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/f6d5376be1edb4d416d56da11e5397a961aca8ae/Qwen3.5-2B-Q4_K_M.gguf",1_280_835_840L,4*GIB,2*GIB,"aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223","Apache-2.0","Q4_K_M"),
  new Entry("LFM2-1.2B-Instruct-GGUF","lfm2-1.2b-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2-1.2B-GGUF","https://huggingface.co/LiquidAI/LFM2-1.2B-GGUF/resolve/5399e76c648f4eb8c053feb1ab747277dea5bf8b/LFM2-1.2B-Q4_K_M.gguf",730_893_248L,3*GIB,GIB+GIB/2,"55175400e3f509a9616227afeffd58d87e80b9f628a5d3d54ada884d85221fed","LFM1.0","Q4_K_M"),
  new Entry("Gemma-3-1B-IT-GGUF","gemma-3-1b-it-q4_k_m.gguf","https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF","https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF/resolve/f9c28bcd85737ffc5aef028638d3341d49869c27/gemma-3-1b-it-Q4_K_M.gguf",806_058_240L,3*GIB,GIB+GIB/2,"8ccc5cd1f1b3602548715ae25a66ed73fd5dc68a210412eea643eb20eb75a135","Gemma","Q4_K_M"),
  new Entry("DeepSeek-R1-Distill-Qwen-1.5B-GGUF","deepseek-r1-distill-qwen-1.5b-q4_0.gguf","https://huggingface.co/ggml-org/DeepSeek-R1-Distill-Qwen-1.5B-Q4_0-GGUF","https://huggingface.co/ggml-org/DeepSeek-R1-Distill-Qwen-1.5B-Q4_0-GGUF/resolve/13473bfed142c4ee3c087f6140fe4911b4ddf9fb/deepseek-r1-distill-qwen-1.5b-q4_0.gguf",1_066_227_008L,4*GIB,2*GIB,"0d3f4820ee66ab44884b8176f17371eb1baa1d63df15740ffd5873d9e03e8978","MIT","Q4_0"),
  // Added 2026-12-04: LFM2/LFM2.5 family, more quantisation levels, and big models streamed from storage (AirLLM-style). Data from scripts/gguf-shape.py.
  new Entry("LFM2.5-230M-GGUF","lfm2.5-230m-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2.5-230M-GGUF","https://huggingface.co/LiquidAI/LFM2.5-230M-GGUF/resolve/03502067c64ce32ac4fe87b0cec0310a1a13d3e9/LFM2.5-230M-Q4_K_M.gguf",153_406_304L,2*GIB,1*GIB,"7bbd90384d3deffe4c646ec9643b212802d32d4ce417c90a1ec9282100650062","LFM1.0","Q4_K_M"),
  new Entry("LFM2.5-230M-Q8_0-GGUF","lfm2.5-230m-q8_0.gguf","https://huggingface.co/LiquidAI/LFM2.5-230M-GGUF","https://huggingface.co/LiquidAI/LFM2.5-230M-GGUF/resolve/03502067c64ce32ac4fe87b0cec0310a1a13d3e9/LFM2.5-230M-Q8_0.gguf",246_598_496L,2*GIB,1*GIB,"855be85429300602eda72958547614703541b7d6dd965a8f8f6052b85a7aa935","LFM1.0","Q8_0"),
  new Entry("LFM2.5-350M-GGUF","lfm2.5-350m-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2.5-350M-GGUF","https://huggingface.co/LiquidAI/LFM2.5-350M-GGUF/resolve/657e078c94084481950a2d555a941481f715536b/LFM2.5-350M-Q4_K_M.gguf",229_312_224L,2*GIB,1*GIB,"7e6f72643caafc9a68256686638c4d7916f2cec76d1df478d4c3ddcd95a6aed4","LFM1.0","Q4_K_M"),
  new Entry("LFM2.5-350M-Q8_0-GGUF","lfm2.5-350m-q8_0.gguf","https://huggingface.co/LiquidAI/LFM2.5-350M-GGUF","https://huggingface.co/LiquidAI/LFM2.5-350M-GGUF/resolve/657e078c94084481950a2d555a941481f715536b/LFM2.5-350M-Q8_0.gguf",379_217_632L,3*GIB,1*GIB+GIB/2,"be036a757295e550098b85e13f6af2735d0fa73b41e1156a40c7d8e8e32a5766","LFM1.0","Q8_0"),
  new Entry("LFM2-350M-GGUF","lfm2-350m-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2-350M-GGUF","https://huggingface.co/LiquidAI/LFM2-350M-GGUF/resolve/8fdc9d526b7ed346b19257551b05816c7912ecc2/LFM2-350M-Q4_K_M.gguf",229_309_376L,2*GIB,1*GIB,"a4d000c7064bd3b2e42c6845836286a899a4e79cf1791da1a6797b58d575957d","LFM1.0","Q4_K_M"),
  new Entry("LFM2-700M-GGUF","lfm2-700m-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2-700M-GGUF","https://huggingface.co/LiquidAI/LFM2-700M-GGUF/resolve/fd39e80d7a5ac61494ffff577e61bbbfddbd0d02/LFM2-700M-Q4_K_M.gguf",468_624_320L,3*GIB,1*GIB+GIB/2,"684e8406dc13321452b3f6aeca432776e2a6a7e1ad6c23f7887b8fe3efbe2efa","LFM1.0","Q4_K_M"),
  new Entry("LFM2-700M-Q8_0-GGUF","lfm2-700m-q8_0.gguf","https://huggingface.co/LiquidAI/LFM2-700M-GGUF","https://huggingface.co/LiquidAI/LFM2-700M-GGUF/resolve/fd39e80d7a5ac61494ffff577e61bbbfddbd0d02/LFM2-700M-Q8_0.gguf",791_565_248L,4*GIB,2*GIB,"0967d902ed270d07cb374a1972bb5da4338d2a303b565cf4eb7948b958e751ab","LFM1.0","Q8_0"),
  new Entry("LFM2.5-1.2B-Instruct-GGUF","lfm2.5-1.2b-instruct-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2.5-1.2B-Instruct-GGUF","https://huggingface.co/LiquidAI/LFM2.5-1.2B-Instruct-GGUF/resolve/8ed288026e23958ad9dfa92d53ed773a8eee7125/LFM2.5-1.2B-Instruct-Q4_K_M.gguf",730_895_168L,4*GIB,2*GIB,"b1b3de114215d9507409a662a501a631095a479a419584e8a2ded6304b19b4f5","LFM1.0","Q4_K_M"),
  new Entry("LFM2.5-1.2B-Instruct-Q5_K_M-GGUF","lfm2.5-1.2b-instruct-q5_k_m.gguf","https://huggingface.co/LiquidAI/LFM2.5-1.2B-Instruct-GGUF","https://huggingface.co/LiquidAI/LFM2.5-1.2B-Instruct-GGUF/resolve/8ed288026e23958ad9dfa92d53ed773a8eee7125/LFM2.5-1.2B-Instruct-Q5_K_M.gguf",843_354_944L,4*GIB,2*GIB,"fa03f3ac4da941a53a0cd4450aacf6a80804c6a1ff885d2fdcbe9406c03215c4","LFM1.0","Q5_K_M"),
  new Entry("LFM2.5-1.2B-Instruct-Q8_0-GGUF","lfm2.5-1.2b-instruct-q8_0.gguf","https://huggingface.co/LiquidAI/LFM2.5-1.2B-Instruct-GGUF","https://huggingface.co/LiquidAI/LFM2.5-1.2B-Instruct-GGUF/resolve/8ed288026e23958ad9dfa92d53ed773a8eee7125/LFM2.5-1.2B-Instruct-Q8_0.gguf",1_246_253_888L,5*GIB,2*GIB+GIB/2,"f6b981dcb86917fa463f78a362320bd5e2dc45445df147287eedb85e5a30d26a","LFM1.0","Q8_0"),
  new Entry("LFM2.5-1.2B-Thinking-GGUF","lfm2.5-1.2b-thinking-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2.5-1.2B-Thinking-GGUF","https://huggingface.co/LiquidAI/LFM2.5-1.2B-Thinking-GGUF/resolve/b71945805f7d4d87dabd73e26098d44bcad6c35f/LFM2.5-1.2B-Thinking-Q4_K_M.gguf",730_899_072L,4*GIB,2*GIB,"4a1e1824f71091f368137b6966094461019f6af3a5aadd96033bee59fc9eaeea","LFM1.0","Q4_K_M"),
  new Entry("OLMoE-1B-7B-0924-GGUF","olmoe-1b-7b-0924-q4_k_m.gguf","https://huggingface.co/allenai/OLMoE-1B-7B-0924-GGUF","https://huggingface.co/allenai/OLMoE-1B-7B-0924-GGUF/resolve/70df85ed7132bf21b5acbcb33817f58e7d3cb949/olmoe-1b-7b-0924-q4_k_m.gguf",4213511776L,6*GIB,5*GIB,"f3ae25f6c7e83efb0e3632ef068b321f4d4a644bcfb6c0e01dd8c00e94e53f14","Apache-2.0","Q4_K_M"),
  new Entry("LFM2.5-2.6B-GGUF","lfm2.5-2.6b-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2.5-2.6B-GGUF","https://huggingface.co/LiquidAI/LFM2.5-2.6B-GGUF/resolve/e7caca5d835a3901a8e0d63e94009429bafafdfc/LFM2.5-2.6B-Q4_K_M.gguf",1_674_455_040L,6*GIB,3*GIB,"02a8b7e17487d326e46d68ce0ba24211e1b80a14c4cd0597fa73c1cd697f52ed","LFM1.0","Q4_K_M"),
  new Entry("LFM2.5-2.6B-Q8_0-GGUF","lfm2.5-2.6b-q8_0.gguf","https://huggingface.co/LiquidAI/LFM2.5-2.6B-GGUF","https://huggingface.co/LiquidAI/LFM2.5-2.6B-GGUF/resolve/e7caca5d835a3901a8e0d63e94009429bafafdfc/LFM2.5-2.6B-Q8_0.gguf",2_874_779_648L,10*GIB,5*GIB,"1e22128dfa128bdfb684da167e74e072d0a056baa7d06d9f280291e2839b0fc9","LFM1.0","Q8_0"),
  new Entry("LFM2.5-8B-A1B-GGUF","lfm2.5-8b-a1b-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2.5-8B-A1B-GGUF","https://huggingface.co/LiquidAI/LFM2.5-8B-A1B-GGUF/resolve/49c14831707011e64d70b2ebd8462ba08d608434/LFM2.5-8B-A1B-Q4_K_M.gguf",5_155_564_768L,17*GIB,8*GIB+GIB/2,"4923ec14f06b968b74d663e5949867d2d9c3bf13a20b8be1a9f9af39989b2bb0","LFM1.0","Q4_K_M"),
  new Entry("LFM2.5-24B-A2B-Streamed-GGUF","lfm2.5-24b-a2b-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2.5-24B-A2B-GGUF","https://huggingface.co/LiquidAI/LFM2.5-24B-A2B-GGUF/resolve/d790f111166905bfb36a81e12a403701ac23a1ca/LFM2.5-24B-A2B-Q4_K_M.gguf",14_526_258_464L,8*GIB,2*GIB+GIB/2,"d3334405b96228eb9908cdebb5c6194908f2da64282bda852afc3a3910c64e7d","LFM1.0","Q4_K_M"),
  new Entry("Qwen2.5-Coder-0.5B-Instruct-Q8_0-GGUF","qwen2.5-coder-0.5b-instruct-q8_0.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/resolve/ebb2015119c907b064c512bf053e945850b5875f/qwen2.5-coder-0.5b-instruct-q8_0.gguf",675_710_848L,4*GIB,2*GIB,"e1a77721fa97d412f121878223eec81fb4ae6f271e18f922d746711f67b344d1","Apache-2.0","Q8_0"),
  new Entry("Qwen2.5-Coder-1.5B-Instruct-Q5_K_M-GGUF","qwen2.5-coder-1.5b-instruct-q5_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/f86cb2c1fa58255f8052cc32aeede1b7482d4361/qwen2.5-coder-1.5b-instruct-q5_k_m.gguf",1_285_494_336L,5*GIB,2*GIB+GIB/2,"f15d02e8e51a5c6f9448b972819acfa66aee4d8bb7d881a8b8ba3d90da08ef09","Apache-2.0","Q5_K_M"),
  new Entry("Qwen2.5-Coder-1.5B-Instruct-Q8_0-GGUF","qwen2.5-coder-1.5b-instruct-q8_0.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/f86cb2c1fa58255f8052cc32aeede1b7482d4361/qwen2.5-coder-1.5b-instruct-q8_0.gguf",1_894_532_160L,7*GIB,3*GIB+GIB/2,"507de59046601282ba768a9789900e6ccf60ed93ddf346730b7c68eb0715bc47","Apache-2.0","Q8_0"),
  new Entry("Qwen2.5-Coder-7B-Instruct-Q3_K_M-GGUF","qwen2.5-coder-7b-instruct-q3_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF/resolve/13fb94bfda8c8cf22497dc57b78f391a9acb426a/qwen2.5-coder-7b-instruct-q3_k_m.gguf",3_808_391_104L,13*GIB,6*GIB+GIB/2,"ff5c64615cf8a44651d208e9d8da1f753feefc21605e6c1ee67957aa77257c3c","Apache-2.0","Q3_K_M"),
  new Entry("Qwen3.5-2B-Instruct-Q8_0-GGUF","qwen3.5-2b-q8_0.gguf","https://huggingface.co/unsloth/Qwen3.5-2B-GGUF","https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/f6d5376be1edb4d416d56da11e5397a961aca8ae/Qwen3.5-2B-Q8_0.gguf",2_012_012_800L,7*GIB,3*GIB+GIB/2,"1b04acba824817554f4ce23639bc8495ff70453b8fcb047900c731521021f2c1","Apache-2.0","Q8_0"),
  new Entry("Qwen3.5-2B-Instruct-Q3_K_M-GGUF","qwen3.5-2b-q3_k_m.gguf","https://huggingface.co/unsloth/Qwen3.5-2B-GGUF","https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/f6d5376be1edb4d416d56da11e5397a961aca8ae/Qwen3.5-2B-Q3_K_M.gguf",1_107_149_056L,5*GIB,2*GIB+GIB/2,"8b049f98461020b7e15797e13413fc63b9b500ffa883c74618b618ecbc2bfccf","Apache-2.0","Q3_K_M"),
  new Entry("Gemma-3-1B-IT-Q8_0-GGUF","gemma-3-1b-it-q8_0.gguf","https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF","https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF/resolve/f9c28bcd85737ffc5aef028638d3341d49869c27/gemma-3-1b-it-Q8_0.gguf",1_069_306_368L,5*GIB,2*GIB+GIB/2,"b205840c5dcef55078e37d344677869a714ffd42a4ae448c48dcfb52e4bb10d5","Gemma","Q8_0"),
  new Entry("Qwen2.5-Coder-14B-Instruct-Streamed-GGUF","qwen2.5-coder-14b-instruct-q4_k_m.gguf","https://huggingface.co/bartowski/Qwen2.5-Coder-14B-Instruct-GGUF","https://huggingface.co/bartowski/Qwen2.5-Coder-14B-Instruct-GGUF/resolve/5b379ec4bf71bafecb5f9081ad28b19939128988/Qwen2.5-Coder-14B-Instruct-Q4_K_M.gguf",8_988_111_072L,8*GIB,2*GIB+GIB/2,"2946d28c9e1bb2bcae6d42e8678863a31775df6f740315c7d7e6d6b6411f5937","Apache-2.0","Q4_K_M"),
  new Entry("Qwen3-Coder-30B-A3B-Streamed-GGUF","qwen3-coder-30b-a3b-instruct-q4_k_m.gguf","https://huggingface.co/unsloth/Qwen3-Coder-30B-A3B-Instruct-GGUF","https://huggingface.co/unsloth/Qwen3-Coder-30B-A3B-Instruct-GGUF/resolve/b17cb02dd882d5b6ab62fc777ad2995f19668350/Qwen3-Coder-30B-A3B-Instruct-Q4_K_M.gguf",18_556_689_568L,8*GIB,2*GIB+GIB/2,"fadc3e5f8d42bf7e894a785b05082e47daee4df26680389817e2093056f088ad","Apache-2.0","Q4_K_M")
 ));
 /** Non-text models (image generation). Never offered for chat, recommendations or team roles; downloadable and verifiable like the rest. */
 private static final List<Entry> AUX;static{List<Entry> l=new ArrayList<>(ImageGen.allEntries());l.addAll(AudioGen.entries());AUX=Collections.unmodifiableList(l);}
 public static List<Entry> auxiliary(){return AUX;}
 /** Text and auxiliary models: everything the downloader and vault may handle. */
 public static synchronized List<Entry> all(){List<Entry> l=new ArrayList<>(entries());l.addAll(AUX);return Collections.unmodifiableList(l);}
 public static boolean known(Entry e){return e!=null&&(AUX.contains(e)||entries().contains(e));}
 /** Like {@link #find} but also matches auxiliary models. */
 public static Entry findAny(String id){Entry e=find(id);if(e!=null||id==null)return e;for(Entry x:AUX)if(x.id.equalsIgnoreCase(id)||x.file.equalsIgnoreCase(id))return x;return null;}
 public static boolean researchOnly(Entry e){return e.license.equals("Qwen Research");}
 private static final List<Entry> CUSTOM=new ArrayList<>();
 public static synchronized List<Entry> entries(){List<Entry> all=new ArrayList<>(MODELS);all.addAll(CUSTOM);return Collections.unmodifiableList(all);}
 /** Suffix appended to user-supplied custom model IDs. */
 public static final String CUSTOM_SUFFIX="-Custom-GGUF";
 public static final int MAX_ID=64, MAX_USER_ID=MAX_ID-CUSTOM_SUFFIX.length();
 public static final long MAX_RAM=256L*GIB;
 /**
  * Single validator for every custom-entry path (UI registration, JSON and legacy deserialization).
  * Returns null when valid, otherwise a short reason. Collisions are checked against built-ins and {@code others}.
  */
 public static String validateCustom(Entry e,List<Entry> others){
  if(e==null)return "null entry";
  if(e.id==null||e.id.isEmpty()||e.id.length()>MAX_ID)return "invalid id length";
  if(!e.id.matches("[A-Za-z0-9][A-Za-z0-9._ -]{0,63}"))return "invalid id chars";
  if(e.file==null||e.file.isEmpty()||e.file.length()>128||e.file.contains("/")||e.file.contains("\\")||e.file.contains("..")||e.file.startsWith("."))return "invalid file";
  if(!e.file.toLowerCase(Locale.ROOT).endsWith(".gguf"))return "invalid extension";
  if(e.sha256==null||!e.sha256.matches("[0-9a-f]{64}"))return "SHA-256 must be 64 lowercase hex chars";
  if(e.bytes<0||e.bytes>MAX_CUSTOM_BYTES)return "invalid bytes";
  if(e.minRam<=0||e.minRam>MAX_RAM)return "invalid minRam";
  if(e.minAvailable<0||e.minAvailable>e.minRam)return "invalid minAvailable";
  if(e.license==null||e.license.isEmpty()||e.license.length()>64)return "invalid license";
  if(e.quant==null||e.quant.isEmpty()||e.quant.length()>32)return "invalid quant";
  if(e.page!=null&&e.page.length()>512||e.download!=null&&e.download.length()>512)return "invalid source";
  for(Entry x:AUX)if(x.id.equalsIgnoreCase(e.id)||x.file.equalsIgnoreCase(e.file)||x.sha256.equalsIgnoreCase(e.sha256))return "collides with built-in model";
  for(Entry x:MODELS)if(x.id.equalsIgnoreCase(e.id)||x.file.equalsIgnoreCase(e.file)||x.sha256.equalsIgnoreCase(e.sha256))return "collides with built-in model";
  if(others!=null)for(Entry x:others){if(x==e)continue;if(x.id.equalsIgnoreCase(e.id))return "duplicate custom id";if(x.file.equalsIgnoreCase(e.file))return "duplicate custom file";if(x.sha256.equalsIgnoreCase(e.sha256))return "duplicate custom entry";}
  return null;
 }
 /**
  * Builds a custom entry from user input with overflow-safe RAM conversion and bounded ID length.
  * @throws IllegalArgumentException with a user-readable reason
  */
 public static Entry customFromInput(String userId,String sha,String ramGib){
  String id=userId==null?"":userId.trim();String hash=sha==null?"":sha.trim().toLowerCase(Locale.ROOT);
  if(id.isEmpty()||id.length()>MAX_USER_ID||!id.matches("[A-Za-z0-9][A-Za-z0-9._ -]*"))throw new IllegalArgumentException("Model ID must be 1-"+MAX_USER_ID+" letters, digits, space, dot, dash or underscore");
  if(!hash.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("SHA-256 must be 64 hex characters");
  long gib;try{gib=Long.parseLong(ramGib==null?"":ramGib.trim());}catch(NumberFormatException ex){throw new IllegalArgumentException("Invalid RAM value");}
  if(gib<=0||gib>MAX_RAM/GIB)throw new IllegalArgumentException("RAM must be between 1 and "+MAX_RAM/GIB+" GiB");
  long minRam=Math.multiplyExact(gib,GIB);
  return new Entry(id+CUSTOM_SUFFIX,"custom-"+hash+".gguf","user-provided","user-provided",0L,minRam,minRam/2,hash,"Custom","Unknown");
 }
 public static boolean isCustom(Entry e){synchronized(ModelCatalog.class){return CUSTOM.contains(e);}}
 public static synchronized void addCustomEntry(Entry e){
  String why=validateCustom(e,CUSTOM);
  if(why!=null)throw new IllegalArgumentException("Invalid custom entry: "+why);
  CUSTOM.add(e);
 }
 /** Atomically swaps a registered custom entry for an updated one (e.g. with its verified size). */
 public static synchronized void replaceCustomEntry(Entry old,Entry updated){
  int i=CUSTOM.indexOf(old);if(i<0)throw new IllegalArgumentException("Custom entry not registered");
  List<Entry> others=new ArrayList<>(CUSTOM);others.remove(i);
  String why=validateCustom(updated,others);if(why!=null)throw new IllegalArgumentException("Invalid custom entry: "+why);
  CUSTOM.set(i,updated);
 }
 public static synchronized List<Entry> customEntries(){return Collections.unmodifiableList(new ArrayList<>(CUSTOM));}
 public static synchronized void clearCustomEntries(){CUSTOM.clear();}
 public static synchronized void removeCustomEntry(Entry e){CUSTOM.remove(e);}
 public static synchronized String serializeCustom(){
  StringBuilder sb=new StringBuilder();sb.append("{\"v\":1,\"custom\":[");
  for(int i=0;i<CUSTOM.size();i++){if(i>0)sb.append(',');Entry e=CUSTOM.get(i);sb.append('{');
   sb.append("\"id\":").append(json(e.id)).append(',');
   sb.append("\"file\":").append(json(e.file)).append(',');
   sb.append("\"page\":").append(json(e.page)).append(',');
   sb.append("\"download\":").append(json(e.download)).append(',');
   sb.append("\"bytes\":").append(e.bytes).append(',');
   sb.append("\"minRam\":").append(e.minRam).append(',');
   sb.append("\"minAvailable\":").append(e.minAvailable).append(',');
   sb.append("\"sha256\":").append(json(e.sha256)).append(',');
   sb.append("\"license\":").append(json(e.license)).append(',');
   sb.append("\"quant\":").append(json(e.quant));
   sb.append('}');}
  sb.append("]}");return sb.toString();
 }
 public static synchronized void deserializeCustom(String data){
  CUSTOM.clear();if(data==null||data.trim().isEmpty())return;
  String s=data.trim();
  if(!s.startsWith("{")){tryLegacy(s);return;}
  int arrStart=s.indexOf('[');int arrEnd=s.lastIndexOf(']');
  if(arrStart<0||arrEnd<arrStart)return;
  String body=s.substring(arrStart+1,arrEnd).trim();
  if(body.isEmpty())return;
  // split top-level objects
  List<String> objs=new ArrayList<>();int depth=0,start=-1;boolean inStr=false,esc=false;
  for(int i=0;i<body.length();i++){char c=body.charAt(i);if(esc){esc=false;continue;}if(c=='\\'){esc=true;continue;}if(c=='"'){inStr=!inStr;continue;}if(inStr)continue;if(c=='{'){if(depth==0)start=i;depth++;}else if(c=='}'){depth--;if(depth==0&&start>=0){objs.add(body.substring(start,i+1));start=-1;}}}
  for(String o:objs){try{
   String id=field(o,"id");String file=field(o,"file");String page=field(o,"page");String download=field(o,"download");
   long bytes=num(o,"bytes");long minRam=num(o,"minRam");long minAvailable=num(o,"minAvailable");
   String sha=field(o,"sha256");String license=field(o,"license");String quant=field(o,"quant");if(quant==null||quant.isEmpty())quant="Q4_K_M";
   if(id==null||file==null||sha==null)continue;
   String lic=license==null?"Custom":license;
   if(quant.length()>32)quant="Q4_K_M";
   Entry e=new Entry(id,file,page==null?"":page,download==null?"":download,bytes,minRam,minAvailable,sha,lic,quant);
   if(validateCustom(e,CUSTOM)==null)CUSTOM.add(e);
  }catch(Exception ignored){}}
 }
 private static String field(String o,String key){Matcher m=Pattern.compile("\""+key+"\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(o);if(!m.find())return null;return unjson(m.group(1));}
 private static long num(String o,String key){Matcher m=Pattern.compile("\""+key+"\"\\s*:\\s*(-?\\d+)").matcher(o);if(!m.find())return 0;try{return Long.parseLong(m.group(1));}catch(NumberFormatException e){return 0;}}
 private static String json(String v){if(v==null)return "null";StringBuilder sb=new StringBuilder("\"");for(int i=0;i<v.length();i++){char c=v.charAt(i);switch(c){case '"':sb.append("\\\"");break;case '\\':sb.append("\\\\");break;case '\n':sb.append("\\n");break;case '\r':sb.append("\\r");break;case '\t':sb.append("\\t");break;default:if(c<0x20)sb.append(String.format("\\u%04x", (int)c));else sb.append(c);}}sb.append('"');return sb.toString();}
 private static String unjson(String v){StringBuilder sb=new StringBuilder();int i=0;while(i<v.length()){char c=v.charAt(i);if(c=='\\'&&i+1<v.length()){char n=v.charAt(i+1);switch(n){case '"':sb.append('"');i+=2;continue;case '\\':sb.append('\\');i+=2;continue;case 'n':sb.append('\n');i+=2;continue;case 'r':sb.append('\r');i+=2;continue;case 't':sb.append('\t');i+=2;continue;case 'u':if(i+5<v.length()){try{sb.append((char)Integer.parseInt(v.substring(i+2,i+6),16));}catch(Exception e){sb.append(n);}i+=6;continue;}default:sb.append(n);i+=2;continue;}}sb.append(c);i++;}return sb.toString();}
 private static void tryLegacy(String data){for(String line2:data.split("\n")){String[] p=line2.split("\\|",-1);if(p.length<9)continue;try{Entry e=new Entry(p[0],p[1],p[2],p[3],Long.parseLong(p[4]),Long.parseLong(p[5]),Long.parseLong(p[6]),p[7],p[8]);if(validateCustom(e,CUSTOM)==null)CUSTOM.add(e);}catch(Exception ignored){}}}
 public static Entry find(String id){if(id==null)return null;for(Entry e:MODELS)if(e.id.equalsIgnoreCase(id)||e.file.equalsIgnoreCase(id))return e;for(Entry e:CUSTOM)if(e.id.equalsIgnoreCase(id)||e.file.equalsIgnoreCase(id))return e;return null;}
 public static String requirements(Entry e){return "ARM64 CPU • Android 8+ (Vision) • "+e.minRam/GIB+" GiB physical RAM • "+(e.minAvailable/(double)GIB)+" GiB available RAM • ~"+String.format(Locale.ROOT,"%.1f",(e.bytes+512L*1024*1024)/(double)GIB)+" GiB free storage • GPU not required (CPU backend)";}
 public static boolean fits(Entry e,long total,long available,long storage,boolean arm64){return fits(e,total,available,storage,arm64,EmbeddedEngine.DEFAULT_CONTEXT);}
 /** total = physical RAM ({@link #physicalRam}); available must cover both the published minimum and the runtime estimate at {@code context}. */
 public static boolean fits(Entry e,long total,long available,long storage,boolean arm64,int context){return arm64&&total>=e.minRam&&available>=requiredAvailable(e,context)&&storage>=e.bytes+512L*1024*1024;}
 /** Larger of the catalogue minimum and the 05.15 estimate (weights + KV cache at context + runtime); minimum only if the shape is unknown. */
 public static long requiredAvailable(Entry e,int context){return Math.max(e.minAvailable,ModelCompat.estimateBytes(ModelCompat.residentWeights(e,e.bytes),ModelCompat.catalogShape(e),context));}
 private static final long[] MARKETED_GIB={1,2,3,4,6,8,10,12,16,18,20,24,32,48,64};
 /**
  * 05.14: physical RAM. ActivityManager.MemoryInfo.totalMem excludes kernel/firmware reservations (an "8 GB" phone
  * reports ~7.3 GiB), so it would fail an 8 GiB requirement. Uses advertisedMem (API 34+) when present; otherwise
  * rounds totalMem up to the next marketed size if it is within 20 % of it.
  */
 public static long physicalRam(long totalMem,long advertisedMem){
  if(advertisedMem>0)return advertisedMem;
  if(totalMem<=0)return 0;
  for(long g:MARKETED_GIB){long size=g*GIB;if(size>=totalMem)return totalMem>=size*8/10?size:totalMem;}
  return totalMem;
 }
 public static Entry recommend(long total,long available,long storage,boolean arm64){return recommend(total,available,storage,arm64,EmbeddedEngine.DEFAULT_CONTEXT);}
 public static Entry recommend(long total,long available,long storage,boolean arm64,int context){Entry best=null;for(Entry e:entries())if(!researchOnly(e)&&!ModelCompat.streamed(e)&&!ModelCompat.catalogUnsupported(e)&&e.bytes>0&&fits(e,total,available,storage,arm64,context)){if(best==null||e.bytes>best.bytes)best=e;}return best;}
 public static String digestGguf(InputStream stream,long maxBytes)throws IOException{return digestWeights(stream,maxBytes,false);}
 /** Image/video parts may be safetensors (e.g. the Wan VAE); text models and custom imports are always GGUF. */
 public static boolean safetensors(Entry e){return e.file.toLowerCase(Locale.ROOT).endsWith(".safetensors");}
 public static String digest(Entry e,InputStream stream,long maxBytes)throws IOException{return digestWeights(stream,maxBytes,safetensors(e));}
 /** SHA-256 of the whole stream after checking the header: GGUF v2/v3, or (when allowed) a safetensors JSON header. */
 public static String digestWeights(InputStream stream,long maxBytes,boolean allowSafetensors)throws IOException {
  if(stream==null||maxBytes<9)throw new IOException("Invalid model input");
  try(InputStream in=stream){MessageDigest hash=MessageDigest.getInstance("SHA-256");byte[] header=new byte[9];int at=0;while(at<header.length){int n=in.read(header,at,header.length-at);if(n<=0)throw new IOException("Truncated model header");at+=n;}
   boolean gguf=header[0]=='G'&&header[1]=='G'&&header[2]=='U'&&header[3]=='F'&&header[4]>=2&&header[4]<=3&&header[5]==0&&header[6]==0&&header[7]==0;
   if(!gguf){if(!allowSafetensors)throw new IOException("Unsupported GGUF header");long len=0;for(int i=7;i>=0;i--)len=len<<8|(header[i]&255);if(len<2||len>100L*1024*1024||header[8]!='{')throw new IOException("Unsupported model header (expected GGUF or safetensors)");}
   hash.update(header);long total=header.length;byte[] buf=new byte[128*1024];int n;while((n=in.read(buf))!=-1){if(n==0)continue;if(total+n>maxBytes)throw new IOException("Model exceeds allowed size");hash.update(buf,0,n);total+=n;}
   StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));return hex.toString();
  }catch(NoSuchAlgorithmException ex){throw new IOException(ex);}
 }
 public static boolean verify(Entry e,InputStream stream)throws IOException{return e.sha256.equals(digest(e,stream,e.bytes>0?e.bytes+32*1024*1024:MAX_CUSTOM_BYTES));}
}