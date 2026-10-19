import java.nio.file.*;
import org.jetbrains.kotlin.cli.jvm.compiler.*;
import org.jetbrains.kotlin.config.CompilerConfiguration;
import org.jetbrains.kotlin.psi.KtPsiFactory;
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer;
import org.jetbrains.kotlin.com.intellij.psi.PsiErrorElement;
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil;
/** Syntaxe seule : ce contrôle ne résout aucun type et ne remplace pas une compilation Android. */
public class ParseKotlin {
 public static void main(String[] paths) throws Exception {
  var disposable=Disposer.newDisposable();int errors=0;
  try {
   var env=KotlinCoreEnvironment.createForProduction(disposable,new CompilerConfiguration(),EnvironmentConfigFiles.JVM_CONFIG_FILES);
   var factory=new KtPsiFactory(env.getProject(),false);
   for(String path:paths) {
    var file=factory.createFile(Path.of(path).getFileName().toString(),Files.readString(Path.of(path)));
    for(var error:PsiTreeUtil.collectElementsOfType(file,PsiErrorElement.class)) {
     System.out.println(path+":"+error.getTextOffset()+": "+error.getErrorDescription());errors++;
    }
   }
  } finally { Disposer.dispose(disposable); }
  if(errors!=0)throw new IllegalStateException("Erreurs de syntaxe : "+errors);
  System.out.println("Syntaxe Kotlin : "+paths.length+" fichiers, aucune erreur PSI. Ce n'est pas une compilation.");
 }
}
