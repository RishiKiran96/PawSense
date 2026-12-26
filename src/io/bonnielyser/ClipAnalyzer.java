package io.bonnielyser;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import org.tensorflow.lite.Interpreter;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CancellationException;

final class ClipAnalyzer {
    static final int IMAGE=224, MAX_SECONDS=15, RATE=16000, AUDIO_N=15600;
    static final long MAX_FILE=256L*1024*1024;
    interface Progress { void phase(String s); }
    static final class Observation {
        Learner.Features features=new Learner.Features();
        String hash, audioNote;
        long duration;
        int frames;
        Bitmap preview;
    }
    final Context context;
    ClipAnalyzer(Context c){context=c;}
    private ByteBuffer model(String name) throws IOException {
        try(AssetFileDescriptor a=context.getAssets().openFd(name); FileInputStream in=new FileInputStream(a.getFileDescriptor())){
            return in.getChannel().map(FileChannel.MapMode.READ_ONLY,a.getStartOffset(),a.getDeclaredLength());
        }
    }
    private static void canceled(){if(Thread.currentThread().isInterrupted())throw new CancellationException();}
    Observation analyze(Uri uri, Progress progress) throws Exception {
        File file=File.createTempFile("analysis-", ".mp4", context.getCacheDir());
        try {
            Observation o = new Observation();
            progress.phase("Reading your clip…");
            MessageDigest sha=MessageDigest.getInstance("SHA-256");
            try(InputStream in=context.getContentResolver().openInputStream(uri); OutputStream out=new FileOutputStream(file)){
                if(in==null)throw new IOException("Android couldn’t open this video.");
                byte[] block=new byte[65536];long size=0;int n;
                while((n=in.read(block))!=-1){canceled();size+=n;if(size>MAX_FILE)throw new IOException("Clip is over 256 MB. Trim it in Gallery and try again.");sha.update(block,0,n);out.write(block,0,n);}
            }
            StringBuilder hex=new StringBuilder();for(byte b:sha.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));o.hash=hex.toString();
            progress.phase("Looking at the video frames…");
            frames(file,o);
            progress.phase("Listening to the audio…");
            try {
                float[] pcm=decode(file,Math.min(o.duration,MAX_SECONDS*1000L));
                if(pcm!=null&&pcm.length>=8000){
                    double rms=0;for(float x:pcm)rms+=x*x;
                    if(Math.sqrt(rms/pcm.length)>=.0015){
                        o.features.sound=sounds(pcm);
                        o.audioNote=describe(o.features.sound);
                    }else o.audioNote="Audio track is very quiet; not used in matching.";
                }else o.audioNote="No usable audio track. Video still analysed.";
            }catch(CancellationException e){throw e;}
            catch(Exception e){o.audioNote="Audio couldn’t be decoded. Video still analysed.";}
            return o;
        }finally{file.delete();}
    }
    private void frames(File file,Observation o) throws Exception {
        try(MediaMetadataRetriever r=new MediaMetadataRetriever(); Interpreter net=new Interpreter(model("vision.tflite"), new Interpreter.Options().setNumThreads(2))){
            r.setDataSource(file.toString());String meta=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            o.duration=meta==null?0:Long.parseLong(meta);
            if(o.duration<850)throw new IOException("Use a clip at least 1 second long. Around 5–15 seconds works best.");
            long end=Math.min(o.duration,MAX_SECONDS*1000L);
            int count=Math.min(12,Math.max(3,(int)(end/550)+1));
            float[] mean=new float[Learner.N_VISION];double transition=0;
            ByteBuffer input=ByteBuffer.allocateDirect(IMAGE*IMAGE*3*4).order(ByteOrder.nativeOrder());
            Bitmap square=Bitmap.createBitmap(IMAGE,IMAGE,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(square);Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
            int[] px=new int[IMAGE*IMAGE], last=null;
            float[][] out=new float[1][Learner.N_VISION];
            try {
                for(int i=0;i<count;i++){
                    canceled();
                    long time=(long)((i+.5)*end*1000./count);
                    Bitmap b=r.getScaledFrameAtTime(time,MediaMetadataRetriever.OPTION_CLOSEST,320,320);
                    if(b==null)continue;
                    if(o.preview==null)o.preview=b.copy(Bitmap.Config.ARGB_8888,false);
                    canvas.drawColor(Color.rgb(125,125,125));
                    float scale=Math.min((float)IMAGE/b.getWidth(),(float)IMAGE/b.getHeight());
                    float w=b.getWidth()*scale,h=b.getHeight()*scale;
                    canvas.drawBitmap(b,null,new RectF((IMAGE-w)/2,(IMAGE-h)/2,(IMAGE+w)/2,(IMAGE+h)/2),p);
                    b.recycle();
                    square.getPixels(px,0,IMAGE,0,0,IMAGE,IMAGE);
                    input.clear();
                    for(int v:px){input.putFloat(((v>>16)&255)/255f);input.putFloat(((v>>8)&255)/255f);input.putFloat((v&255)/255f);}
                    input.rewind();net.run(input,out);
                    double length=0;for(float v:out[0])length+=v*v;
                    if(!Double.isFinite(length)||length<1e-10)continue;
                    float norm=(float)Math.sqrt(length);
                    for(int j=0;j<mean.length;j++)mean[j]+=out[0][j]/norm;
                    int[] m=new int[32*32];
                    for(int y=0;y<32;y++)for(int x=0;x<32;x++){
                        int v=px[(y*7+3)*IMAGE+x*7+3];
                        m[y*32+x]=(3*((v>>16)&255)+6*((v>>8)&255)+(v&255))/10;
                    }
                    if(last!=null){long diff=0;for(int j=0;j<m.length;j++)diff+=Math.abs(m[j]-last[j]);transition+=(double)diff/(m.length*255);}
                    last=m;o.frames++;
                }
            }finally{square.recycle();}
            if(o.frames<2)throw new IOException("Couldn’t decode enough video frames. Try an ordinary MP4 clip.");
            for(int j=0;j<mean.length;j++)mean[j]/=o.frames;
            o.features.vision=mean;o.features.motion=(float)(transition/(o.frames-1));
        }
    }
    private float[] sounds(float[] pcm) throws Exception {
        float[] result=new float[Learner.N_AUDIO];float[][] scores=new float[1][Learner.N_AUDIO];
        ByteBuffer buf=ByteBuffer.allocateDirect(AUDIO_N*4).order(ByteOrder.nativeOrder());
        try(Interpreter net=new Interpreter(model("audio.tflite"),new Interpreter.Options().setNumThreads(2))){
            int windows=0;
            for(int start=0;start<pcm.length;start+=AUDIO_N){
                canceled();
                if(pcm.length-start<AUDIO_N/2&&start>0)break;
                buf.clear();for(int j=0;j<AUDIO_N;j++)buf.putFloat(start+j<pcm.length?pcm[start+j]:0);
                buf.rewind(); net.run(buf,scores);
                for(int j=0;j<result.length;j++)result[j]+=scores[0][j];
                windows++;
            }
            for(int j=0;j<result.length;j++)result[j]/=Math.max(1,windows);
        }
        double length=0;for(float v:result)length+=v*v;
        if(!Double.isFinite(length)||length<1e-10)throw new IOException("Unusable audio embeddings");
        return result;
    }
    private String describe(float[] a) throws IOException {
        ArrayList<String> names=new ArrayList<>();
        try(BufferedReader b=new BufferedReader(new InputStreamReader(context.getAssets().open("sound-labels.txt"),java.nio.charset.StandardCharsets.UTF_8))){
            String line;while((line=b.readLine())!=null)names.add(line);
        }
        if(names.size()!=a.length)return "Sound analysed; no clear label.";
        int n1=-1,n2=-1;
        for(int i=0;i<a.length;i++){
            if(n1<0||a[i]>a[n1]){n2=n1;n1=i;}else if(n2<0||a[i]>a[n2])n2=i;
        }
        if(a[n1]<.25f)return "No clear sound label across the clip.";
        String s=names.get(n1);
        if(n2>=0&&a[n2]>=.28f)s+=" · "+names.get(n2);
        return "Possible sounds: "+s+". They may be background sounds.";
    }
    static float[] decode(File file,long ms) throws IOException {
        MediaExtractor ex=new MediaExtractor();
        MediaCodec codec=null;
        try{
            ex.setDataSource(file.toString());
            MediaFormat fmt=null;
            for(int j=0;j<ex.getTrackCount();j++){
                MediaFormat f=ex.getTrackFormat(j);
                String mime=f.getString(MediaFormat.KEY_MIME);
                if(mime!=null&&mime.startsWith("audio/")){ex.selectTrack(j);fmt=f;break;}
            }
            if(fmt==null)return null;
            int rate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch=fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            int encoding=AudioFormat.ENCODING_PCM_16BIT;
            codec=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            codec.configure(fmt,null,null,0);codec.start();
            int limit=(int)Math.min(MAX_SECONDS*RATE,ms*RATE/1000);
            float[] samples=new float[limit];int written=0;double phase=0;
            boolean inEnd=false,outEnd=false;
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            long deadline=android.os.SystemClock.elapsedRealtime()+25000;
            while(!outEnd&&written<limit){
                canceled();
                if(android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException("Audio decoder timed out");
                if(!inEnd){
                    int n=codec.dequeueInputBuffer(9000);
                    if(n>=0){
                        ByteBuffer b=codec.getInputBuffer(n);
                        long ts=ex.getSampleTime();int len=-1;
                        if(ts>=0&&ts<ms*1000L+150000)len=ex.readSampleData(b,0);
                        if(len<0){codec.queueInputBuffer(n,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inEnd=true;}
                        else {codec.queueInputBuffer(n,0,len,ts,0);ex.advance();}
                    }
                }
                int n=codec.dequeueOutputBuffer(info,9000);
                if(n==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    MediaFormat f=codec.getOutputFormat(); rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);ch=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    encoding=f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
                    if(rate<=0||ch<=0||(encoding!=AudioFormat.ENCODING_PCM_FLOAT&&encoding!=AudioFormat.ENCODING_PCM_16BIT))throw new IOException("Unsupported PCM");
                }else if(n>=0){
                    ByteBuffer b=codec.getOutputBuffer(n);
                    if(info.size>0&&b!=null){
                        b.order(ByteOrder.LITTLE_ENDIAN);b.limit(info.offset+info.size);b.position(info.offset);
                        int bytes=encoding==AudioFormat.ENCODING_PCM_FLOAT?4:2;
                        while(b.remaining()>=bytes*ch&&written<limit){
                            float s=0;for(int c=0;c<ch;c++)s+=bytes==4?b.getFloat():b.getShort()/32768f;
                            s/=ch;phase+=RATE;
                            while(phase>=rate&&written<limit){samples[written++]=Math.max(-1,Math.min(1,s));phase-=rate;}
                        }
                    }
                    outEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(n,false);
                }
            }
            return Arrays.copyOf(samples,written);
        }finally{if(codec!=null)codec.release();ex.release();}
    }
}
