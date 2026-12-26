package io.bonnielyser;
import java.util.*;
import java.nio.file.Files;
import java.io.*;
import org.json.*;
public class DatasetTest {
 static void check(boolean yes,String s){if(!yes)throw new AssertionError(s);}
 static Dataset.Clip clip(int i,int got,int predicted){
   Dataset.Clip c=new Dataset.Clip();c.hash=String.format("%064x",i);c.created=7000+i;c.duration=3900;c.frames=8;c.note="fixture";c.reason="fixture";c.guess=predicted;c.outcome=got;
   c.f=new Learner.Features();c.f.vision=new float[1024];c.f.vision[i]=1;c.f.sound=new float[521];c.f.sound[i]=1;return c;
 }
 public static void main(String[] args)throws Exception {
  File f=Files.createTempDirectory("bonnie-test").resolve("items.json").toFile();
  Dataset d=new Dataset(f);d.load();
  for(Dataset.Clip c:new Dataset.Clip[]{clip(1,0,0),clip(2,1,0),clip(3,2,-1),clip(4,3,1),clip(5,-1,-1)})d.clips.put(c.hash,c);
  String id=UUID.randomUUID().toString();d.events.put(id,new Dataset.Event(id,31,Dataset.MEAL));
  check(d.last(30,true)==-1&&d.last(31,true)==31&&d.last(31,false)==-1,"context excludes later and wrong-type events");
  check(d.samples().size()==3,"only single confirmed outcomes train");
  Dataset.Stats stats=d.stats();check(stats.labelled==3&&stats.attempted==2&&stats.correct==1&&stats.tested[1]==1,"accuracy and abstention math");
  d.save();Dataset e=new Dataset(f);e.load();check(e.samples().size()==3&&e.events.size()==1,"round trip");
  check(e.parse(d.serialize(),true)==0,"backup deduplication");
  JSONObject x=new JSONObject(d.serialize());x.getJSONArray("clips").getJSONObject(0).put("vision",new JSONArray());
  boolean rejected=false;try{e.parse(x.toString(),true);}catch(JSONException ignored){rejected=true;}
  check(rejected&&e.clips.size()==5,"bad restore rejected without mutation");
  System.out.println("PASS: label filtering, accuracy coverage, context, JSON round-trip, merge deduplication, corrupted restore");
 }
}
