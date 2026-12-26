package io.bonnielyser;
import android.app.*;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import java.io.*;
import java.util.*;

public class DeviceTest extends Instrumentation {
 @Override public void onCreate(Bundle args){super.onCreate(args);start();}
 static void check(boolean valid,String failure){if(!valid)throw new AssertionError(failure);}
 @Override public void onStart(){
  Bundle r=new Bundle();int code=0;
  try {
   Context app=getTargetContext();
   File file=new File(app.getCacheDir(),"fixture.mp4");
   try(InputStream in=getContext().getAssets().open("fixture.mp4");FileOutputStream out=new FileOutputStream(file)){
    byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
   }
   ClipAnalyzer.Observation o=new ClipAnalyzer(app).analyze(Uri.fromFile(file), x->{});
   check(o.frames>=4,"Android video frames");
   check(o.features.vision!=null&&o.features.vision.length==1024,"MobileNet output");
   check(o.features.sound!=null&&o.features.sound.length==521,"Audio decode and YAMNet output: "+o.audioNote);
   file.delete();
   File f=new File(app.getCacheDir(),"test-dataset.json");
   Dataset d=new Dataset(f);Dataset.Clip c=new Dataset.Clip();
   c.hash=o.hash;c.note=o.audioNote;c.reason="instrumentation fixture";c.f=o.features;c.frames=o.frames;c.duration=o.duration;c.guess=-1;c.outcome=0;c.created=System.currentTimeMillis();
   d.clips.put(c.hash,c);
   d.events.put("id",new Dataset.Event(UUID.randomUUID().toString(),c.created,Dataset.MEAL));d.save();
   Dataset copy=new Dataset(f);copy.load();
   check(copy.clips.size()==1&&copy.events.size()==1&&copy.clips.get(c.hash).outcome==0,"persisted feedback and events");
   check(copy.stats().labelled==1&&copy.stats().attempted==0,"uncertain not accuracy denominator");
   check(copy.parse(d.serialize(),true)==0,"backup deduplicates");
   check(Learner.predict(o.features,copy.samples()).label==-1,"fresh recordings abstain");
   f.delete();
   r.putString("stream","\nPASS: Android media decoding, two bundled LiteRT models, persistence, backup merge, cold start\n");
   code=-1;
  }catch(Throwable e){r.putString("stream","\nFAIL: "+android.util.Log.getStackTraceString(e));}
  finish(code,r);
 }
}
