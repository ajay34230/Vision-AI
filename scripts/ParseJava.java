import java.util.*;
import java.nio.file.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;
class ParseJava {
 public static void main(String[] args)throws Exception{
  List<java.io.File> files=new ArrayList<>();try(var paths=Files.walk(Path.of(args[0]))){paths.filter(p->p.toString().endsWith(".java")).forEach(p->files.add(p.toFile()));}
  JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();DiagnosticCollector<JavaFileObject> errors=new DiagnosticCollector<>();
  try(var manager=compiler.getStandardFileManager(errors,null,null)){
   JavacTask task=(JavacTask)compiler.getTask(null,manager,errors,List.of("-proc:none"),null,manager.getJavaFileObjectsFromFiles(files));
   for(var tree:task.parse()){};
  }
  for(var d:errors.getDiagnostics())if(d.getKind()==Diagnostic.Kind.ERROR)System.err.println(d);
  if(errors.getDiagnostics().stream().anyMatch(d->d.getKind()==Diagnostic.Kind.ERROR))System.exit(1);
  System.out.println("Java syntax parsed: "+files.size()+" Android source files (not Android type checking)");
 }
}
