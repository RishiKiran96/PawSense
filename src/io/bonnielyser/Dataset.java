package io.bonnielyser;

import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

final class Dataset {
    static final int LIMIT=250, EVENT_LIMIT=400, MAX_BYTES=12*1024*1024;
    static final int MEAL=0, PEE=1, POO=2, BOTH=3, UNOBSERVED=-1;
    static final String[] EVENTS={"Meal","Pee","Poop","Pee + poop"};
    static class Clip {
        String hash, note, reason;
        long created, duration;
        int frames, guess, outcome=UNOBSERVED;
        boolean recent, contextUsed;
        Learner.Features f;
        boolean trainable(){return outcome>=0&&outcome<3;}
    }
    static class Event {
        String id;long time;int type;
        Event(String id,long time,int t){this.id=id;this.time=time;this.type=t;}
    }
    static class Stats {
        int labelled, attempted, correct;
        int[] tested=new int[3],right=new int[3];
    }
    final LinkedHashMap<String,Clip> clips=new LinkedHashMap<>();
    final LinkedHashMap<String,Event> events=new LinkedHashMap<>();
    final AtomicFile file;
    Dataset(File in){file=new AtomicFile(in);}
    void load() throws Exception {
        try(InputStream stream=file.openRead()){parse(readBounded(stream),false);}
        catch(FileNotFoundException e){/* fresh install */}
    }
    void save() throws Exception {
        byte[] content=serialize().getBytes(StandardCharsets.UTF_8);
        FileOutputStream stream=file.startWrite();
        try{stream.write(content);file.finishWrite(stream);}catch(Exception e){file.failWrite(stream);throw e;}
    }
    List<Learner.Sample> samples() {
        List<Learner.Sample> s=new ArrayList<>();
        for(Clip c:clips.values())if(c.trainable())s.add(new Learner.Sample(c.f,c.outcome));
        return s;
    }
    Stats stats(){
        Stats s=new Stats();
        for(Clip c:clips.values())if(c.trainable()){
            s.labelled++;
            if(c.guess>=0){s.attempted++;s.tested[c.outcome]++;if(c.guess==c.outcome){s.correct++;s.right[c.outcome]++;}}
        }
        return s;
    }
    long last(long before,boolean meal){
        long t=-1;
        for(Event e:events.values())if(e.time<=before&&e.time>t&&(meal==(e.type==MEAL)))t=e.time;
        return t;
    }
    String serialize() throws Exception {
        JSONObject root=new JSONObject(); root.put("schema",1);root.put("extractor","mobilenetv3small-yamnet-2026-1");
        JSONArray vs=new JSONArray(), es=new JSONArray();
        for(Clip c:clips.values()){
            JSONObject j=new JSONObject();
            j.put("sha256",c.hash).put("captured_assumed_recent",c.recent).put("context_used",c.contextUsed).put("analysed_ms",c.created)
            .put("duration_ms",c.duration).put("frames",c.frames).put("prediction",c.guess).put("confirmed_outcome",c.outcome)
            .put("audio_observation",c.note).put("prediction_reason",c.reason)
            .put("vision",vector(c.f.vision)).put("motion",c.f.motion).put("minutes_since_meal",c.f.sinceMeal).put("minutes_since_toilet",c.f.sinceToilet);
            if(c.f.sound!=null)j.put("audio",vector(c.f.sound));
            vs.put(j);
        }
        for(Event e:events.values())es.put(new JSONObject().put("id",e.id).put("at_ms",e.time).put("kind",e.type));
        root.put("clips",vs).put("events",es);return root.toString();
    }
    static JSONArray vector(float[] src) throws JSONException {
        JSONArray a=new JSONArray();for(float f:src)a.put((double)f);
        return a;
    }
    static float[] vector(JSONArray a,int n) throws JSONException {
        if(a.length()!=n)throw new JSONException("Invalid feature count");
        float[] f=new float[n];
        double length=0;
        for(int i=0;i<n;i++){double d=a.getDouble(i);if(!Double.isFinite(d)||Math.abs(d)>2)throw new JSONException("Invalid feature");f[i]=(float)d;length+=d*d;}
        if(length<1e-12)throw new JSONException("Empty features");
        return f;
    }
    int parse(String source,boolean merge) throws Exception {
        JSONObject root=new JSONObject(source);
        if(root.getInt("schema")!=1||!"mobilenetv3small-yamnet-2026-1".equals(root.getString("extractor")))throw new IOException("Not a compatible PawSense backup.");
        JSONArray vs=root.getJSONArray("clips"),es=root.getJSONArray("events");
        if(vs.length()>LIMIT||es.length()>EVENT_LIMIT)throw new IOException("Backup exceeds the storage limit.");
        LinkedHashMap<String,Clip> v=new LinkedHashMap<>();LinkedHashMap<String,Event> e=new LinkedHashMap<>();
        for(int i=0;i<vs.length();i++){
            JSONObject j=vs.getJSONObject(i);
            Clip c=new Clip();c.hash=j.getString("sha256");c.created=j.getLong("analysed_ms");c.duration=j.getLong("duration_ms");c.frames=j.getInt("frames");
            c.note=j.optString("audio_observation");c.reason=j.optString("prediction_reason");
            c.recent=j.optBoolean("captured_assumed_recent");c.contextUsed=j.optBoolean("context_used");
            c.guess=j.getInt("prediction");c.outcome=j.getInt("confirmed_outcome");
            if(!c.hash.matches("[0-9a-f]{64}")||c.created<0||c.duration<0||c.frames<2||c.frames>12||c.guess< -1||c.guess>2||c.outcome< -1||c.outcome>3||c.note.length()>300||c.reason.length()>300)throw new IOException("Invalid clip record.");
            c.f=new Learner.Features();
            c.f.vision=vector(j.getJSONArray("vision"),Learner.N_VISION);
            if(j.has("audio"))c.f.sound=vector(j.getJSONArray("audio"),Learner.N_AUDIO);
            c.f.motion=(float)j.getDouble("motion");c.f.sinceMeal=j.optDouble("minutes_since_meal",-1);c.f.sinceToilet=j.optDouble("minutes_since_toilet",-1);
            if(!Float.isFinite(c.f.motion)||c.f.motion<0||c.f.motion>1||!validTime(c.f.sinceMeal)||!validTime(c.f.sinceToilet))throw new IOException("Invalid context.");
            v.put(c.hash,c);
        }
        for(int i=0;i<es.length();i++){
            JSONObject j=es.getJSONObject(i);String id=j.getString("id");UUID.fromString(id);long time=j.getLong("at_ms");int kind=j.getInt("kind");
            if(time<0||kind<0||kind>=EVENTS.length)throw new IOException("Invalid history event.");
            e.put(id,new Event(id,time,kind));
        }
        int vb=clips.size(), eb=events.size();
        if(!merge){clips.clear();events.clear();}
        long newV=v.keySet().stream().filter(k->!clips.containsKey(k)).count();
        long newE=e.keySet().stream().filter(k->!events.containsKey(k)).count();
        if(clips.size()+newV>LIMIT||events.size()+newE>EVENT_LIMIT)throw new IOException("Not enough room to merge this backup. Export your current data first.");
        v.forEach(clips::putIfAbsent);e.forEach(events::putIfAbsent);
        return clips.size()+events.size()-vb-eb;
    }
    static boolean validTime(double t){return Double.isFinite(t)&&(t==-1||(t>=0&&t<=1440));}
    static String readBounded(InputStream input) throws IOException {
        if(input==null)throw new IOException("No file selected");
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] b=new byte[8192];int n,total=0;
        while((n=input.read(b))!=-1){total+=n;if(total>MAX_BYTES)throw new IOException("File is too large.");out.write(b,0,n);}
        return out.toString("UTF-8");
    }
}
