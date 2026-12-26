package android.util;
import java.io.*;
import java.nio.file.*;
/** Host-only stand-in. Android's implementation is used in the APK and tested separately. */
public final class AtomicFile {
 private final File file;
 public AtomicFile(File f){file=f;}
 public FileInputStream openRead() throws IOException{return new FileInputStream(file);}
 public FileOutputStream startWrite() throws IOException{return new FileOutputStream(file+".new");}
 public void finishWrite(FileOutputStream s) throws IOException {s.close();Files.move(Path.of(file+".new"),file.toPath(),StandardCopyOption.REPLACE_EXISTING);}
 public void failWrite(FileOutputStream s){try{s.close();}catch(IOException ignored){} new File(file+".new").delete();}
}
