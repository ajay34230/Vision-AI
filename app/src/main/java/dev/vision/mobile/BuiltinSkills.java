package dev.vision.mobile;

import java.util.*;

/**
 * Built-in skill packs: short, original guidelines attached to team steps by role and task keywords. Kept brief so
 * small on-device models (4k context) still have room for the task; the budget decides how many fit. Android-free.
 */
final class BuiltinSkills {
 static final class Skill {
  final String id,title,text,category;final EnumSet<ModelRouter.Role> roles;final String[] keywords;
  Skill(String id,String title,EnumSet<ModelRouter.Role> roles,String[] keywords,String text){this(id,title,roles,keywords,text,keywords.length==0?CORE:LIFECYCLE);}
  Skill(String id,String title,EnumSet<ModelRouter.Role> roles,String[] keywords,String text,String category){this.id=id;this.title=title;this.roles=roles;this.keywords=keywords;this.text=text;this.category=category;}
 }
 static final String CORE="Always on",LIFECYCLE="Software lifecycle",LANGUAGE="Languages & platforms";
 static final List<String> CATEGORIES=List.of(CORE,LIFECYCLE,LANGUAGE);
 private static Skill lang(String id,String title,String[] keywords,String text){return new Skill(id,title,CODE_REVIEW,keywords,text,LANGUAGE);}
 private static final EnumSet<ModelRouter.Role> PLAN=EnumSet.of(ModelRouter.Role.PLANNER),PLAN_EXPERT=EnumSet.of(ModelRouter.Role.PLANNER,ModelRouter.Role.EXPERT,ModelRouter.Role.REVIEWER);
 private static final EnumSet<ModelRouter.Role> CODE=EnumSet.of(ModelRouter.Role.CODER,ModelRouter.Role.EXPERT),
  CODE_REVIEW=EnumSet.of(ModelRouter.Role.CODER,ModelRouter.Role.EXPERT,ModelRouter.Role.REVIEWER),ALL=EnumSet.allOf(ModelRouter.Role.class);
 static final List<Skill> ALL_SKILLS=List.of(
  new Skill("planning","Planning",EnumSet.of(ModelRouter.Role.PLANNER),new String[]{},
   "Restate the goal in one line. List assumptions. Split work into small ordered steps, each with a check that proves it works. Name files and data that change. Call out risks and what is out of scope."),
  new Skill("requirements","Requirements check",EnumSet.of(ModelRouter.Role.PLANNER,ModelRouter.Role.REVIEWER),new String[]{},
   "Turn the request into a checklist of concrete requirements (inputs, outputs, errors, limits). Every item must be satisfied or explicitly reported as not done."),
  new Skill("design-brief","Design brief",EnumSet.of(ModelRouter.Role.DESIGNER),new String[]{},
   "Start from who the user is and the one task they came to do. Map the flow screen by screen, list the data each screen shows and the actions it offers, then specify layout, components, states and copy precisely enough to build without guessing."),
  new Skill("ui-design","UI design",EnumSet.of(ModelRouter.Role.DESIGNER),new String[]{"ui","screen","layout","design","page","app"},
   "Use one clear primary action per screen, a consistent spacing scale (4/8/12/16/24), readable type sizes (body 14-16sp), and touch targets of at least 48dp. Define empty, loading, error and success states. Keep colours few and accessible (contrast 4.5:1)."),
  new Skill("motion","Motion and animation",EnumSet.of(ModelRouter.Role.DESIGNER,ModelRouter.Role.CODER),new String[]{"animation","animate","transition","motion","progress"},
   "Animate to explain change, not to decorate: 150-300 ms, ease-out for entering, ease-in for leaving. Show real progress (determinate when size is known). Respect reduced-motion settings."),
  new Skill("accessibility","Accessibility",EnumSet.of(ModelRouter.Role.DESIGNER,ModelRouter.Role.REVIEWER),new String[]{"ui","screen","button","form","accessib"},
   "Every control has a label for screen readers, focus order follows reading order, text scales without clipping, and information is never shown by colour alone."),
  lang("android","Android",new String[]{"android","kotlin","activity","fragment","compose","apk","gradle"},
   "Never block the main thread with I/O or network. Survive rotation and process death (save state). Request runtime permissions only when needed and handle denial. Use lifecycle-aware cancellation for background work."),
  lang("web","Web (HTML/CSS)",new String[]{"html","css","website","web","page","tailwind","sass","scss"},
   "Use semantic HTML, responsive layout (flex/grid, mobile first), no inline secrets, escape user content before inserting it into the page, and keep scripts free of global leaks."),
  lang("python","Python",new String[]{"python","django","flask","fastapi","pandas","numpy","py","pip"},
   "Use type hints and clear names, validate inputs, raise specific exceptions, avoid mutable default arguments, close files with 'with', and include small runnable examples or tests."),
  new Skill("clean-code","Clean code",CODE,new String[]{},
   "Return complete code, not fragments or TODOs. Keep functions small with one job. Handle errors where they can be acted on. Prefer the simplest correct solution and keep existing behaviour unless asked to change it."),
  new Skill("debugging","Debugging",EnumSet.of(ModelRouter.Role.EXPERT,ModelRouter.Role.REVIEWER),new String[]{"bug","error","fix","crash","exception","fail","broken","debug"},
   "Reproduce the problem from the symptoms, find the root cause (not just the symptom), fix it at the source, and state how to verify the fix. Check nearby code for the same mistake."),
  new Skill("security","Security",CODE_REVIEW,new String[]{"login","password","auth","token","key","upload","sql","input","network","api","file"},
   "Never hard-code secrets. Validate and bound all input, use parameterised queries, check paths stay inside allowed folders, use HTTPS, and do not log sensitive data."),
  new Skill("performance","Performance",EnumSet.of(ModelRouter.Role.EXPERT,ModelRouter.Role.REVIEWER),new String[]{"slow","performance","optimi","fast","memory","large","speed"},
   "Measure before optimising. Avoid repeated work in loops, load large data lazily or in pages, release resources, and keep memory bounded."),
  new Skill("testing","Testing",CODE_REVIEW,new String[]{"test","verify","assert","check"},
   "Cover the normal case, boundaries (empty, one, many, maximum) and failure paths. Tests must fail when the code is wrong and must not depend on order or timing."),
  // ---- software lifecycle ----
  new Skill("full-stack","End-to-end delivery",PLAN,new String[]{"full stack","fullstack","end to end","complete app","full app","production","mvp","from scratch","whole app"},
   "Deliver in thin vertical slices: data model, then API or logic, then UI, then tests and docs, so each slice runs. Fix the tech stack, folder layout and naming first. Define done for each slice (builds, tests pass, feature works)."),
  new Skill("milestones","Milestones and estimates",PLAN,new String[]{"project","roadmap","milestone","estimate","timeline","sprint","plan"},
   "Group steps into milestones that each ship something usable. Put risky or unknown parts first. Give each step a size (S/M/L) and its dependency. Keep a short list of open questions instead of guessing."),
  new Skill("architecture","Architecture",PLAN_EXPERT,new String[]{"architecture","architect","structure","module","layer","backend","microservice","scalab","scaling","system design","monolith"},
   "Separate UI, domain logic and data access; dependencies point inward to the domain. One module per responsibility, small public interfaces, no cycles. Choose the simplest architecture that meets today's scale and note what would change at 10x."),
  new Skill("data-model","Data modelling",PLAN_EXPERT,new String[]{"database","schema"," table ","tables","sqlite","postgres","mysql","mongo","firebase"," room ","migration","entity","orm"},
   "Model entities and relations first; give every table a primary key, explicit types, NOT NULL where possible, foreign keys and indexes for frequent lookups. Version the schema and write forward migrations that keep existing data."),
  new Skill("api-design","API design",PLAN_EXPERT,new String[]{"api","endpoint"," rest ","restful","graphql","grpc","http","webhook","route"},
   "Use resource names and correct HTTP verbs/status codes, consistent JSON (camelCase or snake_case, not both), pagination for lists, idempotent retries, versioning, and one error format with a message and code. Validate every request and document examples."),
  new Skill("errors","Error handling",CODE,new String[]{"error","exception","retry","timeout","failure","crash","offline"},
   "Fail fast on programmer errors; recover from expected ones (network, missing file, bad input) with a clear user message and a next step. Never swallow exceptions silently. Retries use backoff and a limit. Clean up resources in finally/using/defer."),
  new Skill("concurrency","Concurrency",PLAN_EXPERT,new String[]{"thread","async","concurren","parallel"," race ","coroutine"," lock ","mutex","background","worker","queue"},
   "Keep shared mutable state minimal and guarded by one lock or confined to one thread. Never block the UI thread. Make cancellation and timeouts explicit. Avoid holding locks during I/O. Test with repeated runs for races."),
  new Skill("observability","Logging and monitoring",CODE_REVIEW,new String[]{"log","logging","monitor","metric","trace","telemetry","crash report"},
   "Log events with level, context and IDs, not sensitive data. Errors include what failed and why. Add counters or timings for slow paths. Make logs useful to someone who cannot reproduce the bug."),
  new Skill("refactoring","Refactoring",PLAN_EXPERT,new String[]{"refactor","clean up","cleanup","rewrite","legacy","restructure","technical debt","simplify"},
   "Keep behaviour identical: lock it with tests first, then change in small steps that each compile and pass. Rename for clarity, extract duplicated code, delete dead code. Do not mix refactoring with new features."),
  new Skill("docs","Documentation",EnumSet.of(ModelRouter.Role.CODER,ModelRouter.Role.REVIEWER),new String[]{"readme","document","docs","documentation","comment","tutorial","guide"},
   "README: what it is, how to install, run and test, configuration, and a short example. Comment why, not what. Public functions state inputs, outputs, errors. Keep docs next to the code they describe and update them in the same change."),
  new Skill("git","Version control",CODE_REVIEW,new String[]{"git","commit","branch","merge","pull request","rebase","github","gitlab"},
   "Small commits with one purpose and a message saying what and why. Never commit secrets, build output or large binaries; keep a .gitignore. Branch per feature; review before merge; tag releases."),
  new Skill("ci-cd","Build and CI/CD",PLAN_EXPERT,new String[]{"ci","cd","pipeline","github actions","workflow","build script","build system","gradle","maven","makefile","cmake","docker"},
   "One command builds and tests from a clean checkout. CI runs build, lint and tests on every change and fails loudly. Pin tool and dependency versions. Cache dependencies, not results. Secrets come from the CI secret store."),
  new Skill("release","Deployment and release",PLAN_EXPERT,new String[]{"deploy","release","publish","play store","app store","hosting","kubernetes","cloud","versioning"},
   "Version every release (semantic versioning) with a changelog. Keep config per environment outside the code. Make deploys repeatable and reversible: health check, staged rollout, rollback plan. Back up data before migrations."),
  new Skill("dependencies","Dependencies",CODE_REVIEW,new String[]{"dependency","dependencies","library","package","npm","yarn","pip","cargo","pub","nuget","composer","gem"},
   "Prefer the standard library and well-maintained, permissively licensed packages. Pin versions with a lockfile. Check licences and known vulnerabilities. Wrap third-party APIs behind your own interface so they can be replaced."),
  new Skill("i18n","Languages and localisation",EnumSet.of(ModelRouter.Role.DESIGNER,ModelRouter.Role.CODER,ModelRouter.Role.REVIEWER),new String[]{"translat","localiz","localis","locale","i18n","multilingual","hindi","rtl","language support"},
   "Keep all user-visible text in resource files, never concatenated sentences. Use placeholders and plural rules, Unicode everywhere, locale-aware dates, numbers and currency, and layouts that allow 40% longer text and right-to-left scripts."),
  new Skill("privacy","Privacy",PLAN_EXPERT,new String[]{"privacy","personal data","user data","gdpr","analytics","tracking","consent"," location","contacts"},
   "Collect only the data a feature needs, say why, and ask consent before collecting or sharing. Store sensitive data encrypted, keep it on device when possible, and let users export and delete it."),
  new Skill("offline","Offline and sync",PLAN_EXPERT,new String[]{"offline"," sync ","synchron","cache","local first"},
   "Read from a local store first and sync in the background. Queue writes made offline, retry them with backoff, and resolve conflicts with a stated rule (last write wins or merge). Show sync state to the user."),
  new Skill("codebase","Working in existing code",EnumSet.of(ModelRouter.Role.PLANNER,ModelRouter.Role.EXPERT),new String[]{"existing","codebase","my project","my code","this code","legacy","integrate"},
   "Read the surrounding code first and follow its style, structure and libraries. Change the minimum needed, keep public interfaces stable, and list every file touched. Do not reformat unrelated code."),
  // ---- languages and platforms ----
  lang("java","Java",new String[]{" java ","spring boot"," spring ","jvm","maven"},
   "Use final and immutability where possible, try-with-resources, Optional instead of null returns in APIs, specific exceptions, generics without raw types, and java.time for dates. Prefer composition over inheritance."),
  lang("kotlin","Kotlin",new String[]{"kotlin","kt","kts","ktor","jetpack compose"},
   "Prefer val and data classes, null-safety without !!, sealed classes for state, coroutines with structured concurrency (viewModelScope/lifecycleScope), and extension functions only when they read naturally."),
  lang("javascript","JavaScript / Node.js",new String[]{"javascript","js"," node ","nodejs","expressjs"," express ","react","vue","svelte","jsx","mjs","npm"},
   "Use const/let, strict equality, async/await with try/catch, modules, no global state. Escape user content (no innerHTML with input). Validate input on the server. Handle promise rejections. Keep components small and pure."),
  lang("typescript","TypeScript",new String[]{"typescript","ts","tsx","angular","nestjs","deno"},
   "Enable strict mode. Type public APIs explicitly, avoid any (use unknown and narrow), model states with discriminated unions, and keep runtime validation at boundaries because types vanish at runtime."),
  lang("c","C",new String[]{"in c ","c code","c program","c language","ansi c","embedded","firmware","microcontroller","arduino"},
   "Check every return value and allocation, bound every buffer (snprintf, not sprintf), free what you allocate on every path, avoid undefined behaviour (overflow, uninitialised reads), and compile with warnings as errors."),
  lang("cpp","C++",new String[]{"c++","cpp","cxx","hpp","qt","unreal","stl"},
   "Use RAII and smart pointers (unique_ptr first), no raw new/delete, const correctness, references for non-null, std containers and algorithms, and move semantics. Avoid undefined behaviour; build with sanitizers in tests."),
  lang("csharp","C# / .NET",new String[]{"c#","csharp","cs","net","dotnet","asp"," unity ","blazor","xamarin","maui"},
   "Use async/await end to end (no .Result), using for IDisposable, nullable reference types, records for data, LINQ for clarity not cleverness, and dependency injection. In Unity avoid allocations in Update."),
  lang("go","Go",new String[]{"golang","goroutine","go mod","in go ","go code","go program","go service","go api","go server","using go "},
   "Return errors and wrap them with context (fmt.Errorf with %w); never ignore them. Pass context.Context for cancellation. Keep interfaces small and defined by consumers. Avoid goroutine leaks; close channels from the sender. Run gofmt and go vet."),
  lang("rust","Rust",new String[]{" rust ","rs","cargo","tokio"," crate "},
   "Model errors with Result and ?, avoid unwrap outside tests, prefer borrowing over cloning, keep unsafe out or tiny and documented, use enums for state, and let clippy and rustfmt guide style."),
  lang("swift","Swift / iOS",new String[]{"swift","ios","swiftui","uikit","xcode","iphone","ipad","macos"},
   "Prefer let, structs and enums, optionals with guard let (no force unwrap), async/await and actors for concurrency, @MainActor for UI updates, and value types for models. Follow Apple's Human Interface Guidelines."),
  lang("objc","Objective-C",new String[]{"objective-c","objective c","objc"},
   "Use ARC, nullability annotations, properties with correct attributes (copy for strings/blocks), weak self in blocks to avoid retain cycles, and NSError out-parameters for recoverable errors."),
  lang("dart","Dart / Flutter",new String[]{" dart ","flutter"},
   "Use sound null safety, const constructors, small widgets, and one state management approach consistently. Keep build methods pure and fast; do work in async functions and dispose controllers."),
  lang("php","PHP",new String[]{"php","laravel","symfony","wordpress"},
   "Use strict_types, typed properties and returns, PDO prepared statements, password_hash, output escaping with htmlspecialchars, Composer autoloading, and no secrets in the web root."),
  lang("ruby","Ruby / Rails",new String[]{"ruby","rails","rb","sinatra"},
   "Follow Rails conventions, strong parameters, scopes and validations in models, background jobs for slow work, avoid N+1 queries (includes), and keep methods short with expressive names."),
  lang("sql","SQL",new String[]{"sql","query","postgresql","sqlite","mysql","join"},
   "Always use parameters, never string-concatenated values. Select only needed columns, index filter and join columns, use transactions for multi-step changes, and check query plans for slow queries."),
  lang("shell","Shell scripts",new String[]{"bash","shell","sh","zsh","terminal","linux","cron"},
   "Start with set -euo pipefail, quote every variable, use $(...) not backticks, check required commands exist, use mktemp and trap for cleanup, and never parse ls output."),
  lang("powershell","PowerShell",new String[]{"powershell","ps1","windows script"},
   "Use approved verb-noun names, Set-StrictMode, $ErrorActionPreference = 'Stop', try/catch, parameters with types and validation, and objects in the pipeline rather than formatted text."),
  lang("lua","Lua",new String[]{"lua","love2d","roblox","luau"},
   "Use local everywhere, avoid globals, remember tables are 1-indexed, check nil before indexing, and use pcall for recoverable errors. Keep per-frame code allocation-free in games."),
  lang("r","R",new String[]{"in r ","r code","r script","using r ","rstudio","tidyverse","ggplot","dplyr"},
   "Write vectorised code instead of loops where clear, use tidyverse or base R consistently, set seeds for reproducibility, check NA handling explicitly, and label every plot axis with units."),
  lang("julia","Julia",new String[]{"julia","jl"},
   "Write type-stable functions, avoid global variables in hot code, use broadcasting with dot syntax, and benchmark with BenchmarkTools before optimising."),
  lang("scala","Scala",new String[]{"scala","akka","spark","sbt"},
   "Prefer immutable values and case classes, Option/Either over null and exceptions, pattern matching over casts, and pure functions with effects at the edges."),
  lang("haskell","Haskell",new String[]{"haskell","hs","ghc","cabal"},
   "Keep IO at the edges and logic pure, use Maybe/Either for failure, give top-level type signatures, avoid partial functions (head, fromJust), and use strict data for accumulators."),
  lang("elixir","Elixir / Erlang",new String[]{"elixir","phoenix","erlang","exs","otp"},
   "Let it crash under supervisors, use pattern matching and {:ok, value}/{:error, reason} tuples, keep processes for state not code organisation, and pipe data through small functions."),
  lang("perl","Perl",new String[]{" perl ","pl"},
   "Use strict and warnings, lexical variables (my), three-argument open with error checks, and modules from CPAN rather than hand-written parsers."),
  lang("matlab","MATLAB / Octave",new String[]{"matlab","octave","simulink"},
   "Preallocate arrays, vectorise loops, use functions instead of scripts for reuse, and validate input sizes with arguments blocks or assert."),
  lang("zig","Zig",new String[]{"zig"},
   "Pass allocators explicitly, handle every error with try or catch, use defer/errdefer for cleanup, and prefer slices with lengths over sentinel pointers."),
  lang("asm","Assembly",new String[]{"assembly","asm","nasm","arm64 assembly","x86"},
   "Follow the platform calling convention, preserve callee-saved registers, keep the stack aligned, comment each block's purpose and register use, and test against a reference implementation in C."),
  lang("solidity","Solidity / smart contracts",new String[]{"solidity","smart contract","ethereum","evm"},
   "Use checks-effects-interactions, guard against reentrancy, use the latest compiler with overflow checks, restrict privileged functions, avoid tx.origin, and test every path; contracts are hard to change once deployed."),
  lang("gamedev","Game development",new String[]{" game","godot","gdscript"," unity ","unreal","sprite","physics"},
   "Separate fixed-timestep updates from rendering, scale movement by delta time, pool frequently created objects, keep input handling in one place, and profile on the slowest target device."),
  lang("ml","Machine learning / data science",new String[]{"machine learning","ml","model training","pytorch","tensorflow","dataset","notebook","jupyter","sklearn"},
   "Split train/validation/test before any preprocessing, fix random seeds, track data and parameters for each run, compare against a simple baseline, and report metrics with their dataset."),
  // ---- review ----
  new Skill("review","Code review",EnumSet.of(ModelRouter.Role.REVIEWER),new String[]{},
   "Check each requirement is met, then correctness, crashes, edge cases, security and readability. Report only real problems with the exact fix. If everything is correct, say PASS — do not invent issues.")
 );

 /** Lower-cases and turns punctuation into spaces (keeping + and # for C++/C#), padded, so short keywords match whole words. */
 static String normalise(String task){String t=(task==null?"":task.toLowerCase(Locale.ROOT)).replaceAll("[^a-z0-9+#\\u0080-\\uffff]+"," ").trim();return " "+t+" ";}
 static boolean matches(Skill s,String normalised){for(String k:s.keywords){String p=k.length()<=3?" "+k+" ":k;if(normalised.contains(p))return true;}return false;}
 /** Skills for one step: matched languages first, then other keyword matches, then role defaults, within {@code budget} chars. */
 static List<Skill> pick(ModelRouter.Role role,String task,int budget){
  String t=normalise(task);List<Skill> langs=new ArrayList<>(),matched=new ArrayList<>(),defaults=new ArrayList<>();
  for(Skill s:ALL_SKILLS){if(!s.roles.contains(role))continue;if(s.keywords.length==0)defaults.add(s);else if(matches(s,t))(s.category.equals(LANGUAGE)?langs:matched).add(s);}
  List<Skill> out=new ArrayList<>();int used=0;for(List<Skill> group:List.of(langs,matched,defaults))for(Skill s:group){int size=s.title.length()+s.text.length()+4;if(used+size>budget)continue;out.add(s);used+=size;}
  return out;
 }
 static List<Skill> inCategory(String category){List<Skill> out=new ArrayList<>();for(Skill s:ALL_SKILLS)if(s.category.equals(category))out.add(s);return out;}
 static String guidance(ModelRouter.Role role,String task,int budget){List<Skill> skills=pick(role,task,budget);if(skills.isEmpty())return "";StringBuilder b=new StringBuilder("Guidelines:");for(Skill s:skills)b.append("\n- ").append(s.title).append(": ").append(s.text);return b.toString();}
}
