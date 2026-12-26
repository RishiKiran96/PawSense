package io.bonnielyser;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final DateFormat date=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT);
    Dataset data;
    LinearLayout root, page;
    int bg, surface, card, ink, muted, accent, onAccent, tint, onTint, stroke;
    boolean dark, busy, useRecent, closed, dataError, autoSpeak;
    SpeechGuide speech;
    String phase="", error="";
    int tab=0;
    Dataset.Clip active;
    ClipAnalyzer.Observation current;
    static final int VIDEO=20,BACKUP=21,RESTORE=22,CSV=23;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        data=new Dataset(new File(getFilesDir(),"bonnielyser.json"));
        autoSpeak=getPreferences(MODE_PRIVATE).getBoolean("autoSpeak",false);
        speech=new SpeechGuide(this,()->toast("No installed offline English voice. Read the result with your screen reader or install an offline voice in Android settings."));
        try{data.load();}catch(Exception e){dataError=true;error="Saved data couldn’t be read. It was left untouched.";}
        if(state!=null){tab=state.getInt("tab");String hash=state.getString("active");if(hash!=null)active=data.clips.get(hash);useRecent=state.getBoolean("recent");}
        for(File f:Optional.ofNullable(getCacheDir().listFiles()).orElse(new File[0]))if(f.getName().startsWith("analysis-"))f.delete();
        render();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putInt("tab",tab);state.putBoolean("recent",useRecent);
        if(active!=null)state.putString("active",active.hash);
    }
    @Override protected void onStop(){if(speech!=null)speech.stop();super.onStop();}
    @Override protected void onDestroy(){closed=true;if(speech!=null)speech.close();worker.shutdownNow();super.onDestroy();}
    int dp(float v){return Math.round(getResources().getDisplayMetrics().density*v);}
    int c(int a){return getColor(a);}
    private void colors(){
        dark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        bg=c(dark?android.R.color.system_neutral1_900:android.R.color.system_neutral1_50);
        surface=c(dark?android.R.color.system_neutral1_800:android.R.color.system_neutral1_10);
        card=dark?blend(bg,c(android.R.color.system_accent2_700),.38f):c(android.R.color.system_accent2_50);
        ink=c(dark?android.R.color.system_neutral1_50:android.R.color.system_neutral1_900);
        muted=c(dark?android.R.color.system_neutral2_200:android.R.color.system_neutral2_700);
        accent=c(dark?android.R.color.system_accent1_200:android.R.color.system_accent1_700);
        onAccent=c(dark?android.R.color.system_accent1_900:android.R.color.system_accent1_0);
        tint=c(dark?android.R.color.system_accent1_800:android.R.color.system_accent1_100);
        onTint=c(dark?android.R.color.system_accent1_100:android.R.color.system_accent1_900);
        stroke=c(dark?android.R.color.system_neutral2_600:android.R.color.system_neutral2_200);
    }
    static int blend(int a,int b,float m){
        return Color.rgb((int)(Color.red(a)*(1-m)+Color.red(b)*m),(int)(Color.green(a)*(1-m)+Color.green(b)*m),(int)(Color.blue(a)*(1-m)+Color.blue(b)*m));
    }
    GradientDrawable shape(int color,int radius,boolean outline){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));if(outline)g.setStroke(dp(1),stroke);return g;
    }
    LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    TextView label(String str,int size,int color,int weight){
        TextView v=new TextView(this);v.setText(str);v.setTextSize(size);v.setTextColor(color);v.setTypeface(Typeface.create(Typeface.create("sans-serif",Typeface.NORMAL),weight,false));v.setLineSpacing(dp(2),1.03f);v.setIncludeFontPadding(false);return v;
    }
    void line(LinearLayout container,String str,int size,int color,int weight){container.addView(label(str,size,color,weight),new LinearLayout.LayoutParams(-1,-2));}
    void gap(LinearLayout l,int n){l.addView(new Space(this),new LinearLayout.LayoutParams(1,dp(n)));}
    void inset(LinearLayout l,int all){l.setPadding(dp(all),dp(all),dp(all),dp(all));}
    LinearLayout panel(int color){
        LinearLayout box=column();box.setBackground(shape(color,28,false));inset(box,20);page.addView(box,new LinearLayout.LayoutParams(-1,-2));return box;
    }
    TextView button(String s, boolean primary, Runnable action){
        TextView b=label(s,15,primary?onAccent:onTint,650);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(56));b.setPadding(dp(13),dp(7),dp(13),dp(7));
        int color=primary?accent:tint;
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x30ffffff:0x26000000),shape(color,28,false),shape(Color.WHITE,28,false)));
        b.setOnClickListener(v->action.run());b.setFocusable(true);b.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(host,info);info.setClassName(android.widget.Button.class.getName());}
        });return b;
    }
    void action(LinearLayout p,String text,boolean primary,Runnable r){p.addView(button(text,primary,r),new LinearLayout.LayoutParams(-1,-2));}
    void two(LinearLayout parent,String left,Runnable a,String right,Runnable b){
        LinearLayout bar=row();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(8);
        bar.addView(button(left,false,a),lp);bar.addView(button(right,false,b),new LinearLayout.LayoutParams(0,-2,1));parent.addView(bar);
    }
    void render(){
        colors();
        root=column();root.setBackgroundColor(bg);
        final LinearLayout laidOut=root;
        laidOut.post(()->{
            WindowInsetsController bars=laidOut.getWindowInsetsController();
            if(bars!=null){
                int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                bars.setSystemBarsAppearance(dark?0:mask,mask);
            }
        });
        root.setOnApplyWindowInsetsListener((v,wi)->{android.graphics.Insets i=wi.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return wi;});
        LinearLayout header=row();header.setPadding(dp(20),dp(10),dp(20),dp(12));
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.app_icon);icon.setBackground(shape(accent,14,false));icon.setClipToOutline(true);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(icon,new LinearLayout.LayoutParams(dp(37),dp(37)));
        LinearLayout brand=column();LinearLayout.LayoutParams bw=new LinearLayout.LayoutParams(0,-2,1);bw.leftMargin=dp(11);
        line(brand,"PawSense",20,ink,720);gap(brand,4);line(brand,"ACCESSIBLE PET COMPANION",10,muted,700);header.addView(brand,bw);
        TextView local=label("●  OFFLINE",11,onTint,690);local.setGravity(Gravity.CENTER);local.setPadding(dp(10),dp(7),dp(10),dp(7));local.setBackground(shape(tint,20,false));header.addView(local);
        root.addView(header,new LinearLayout.LayoutParams(-1,-2));

        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        page=column();page.setPadding(dp(20),dp(8),dp(20),dp(24));scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(tab==0)analysePage();else if(tab==1)history();else settings();
        LinearLayout nav=row();nav.setBackgroundColor(surface);nav.setPadding(dp(9),dp(7),dp(9),dp(7));
        String[] names={"Analyse","History","Data"};String[] icons={"◎","◷","▦"};
        for(int i=0;i<3;i++){
            int which=i;LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setContentDescription(names[i]+(tab==i?", selected":""));
            TextView navIcon=label(icons[i],23,tab==i?onTint:muted,600);navIcon.setGravity(Gravity.CENTER);
            if(tab==i)navIcon.setBackground(shape(tint,24,false));item.addView(navIcon,new LinearLayout.LayoutParams(dp(58),dp(31)));
            gap(item,4);TextView word=label(names[i],12,tab==i?ink:muted,tab==i?720:500);word.setGravity(Gravity.CENTER);item.addView(word);
            item.setMinimumHeight(dp(53));item.setFocusable(true);item.setOnClickListener(v->{tab=which;render();});
            nav.addView(item,new LinearLayout.LayoutParams(0,-2,1));
        }
        root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);root.requestApplyInsets();
    }
    void analysePage(){
        if(!error.isEmpty()){
            LinearLayout box=panel(card);line(box,error,15,ink,650);gap(page,12);
        }
        if(busy){
            LinearLayout box=panel(tint);line(box,phase,25,onTint,660);gap(box,17);
            ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setIndeterminate(true);bar.setIndeterminateTintList(ColorStateList.valueOf(accent));
            box.addView(bar,new LinearLayout.LayoutParams(-1,dp(9)));gap(box,14);line(box,"Video and sound are processed entirely on this phone.",14,onTint,430);return;
        }
        if(active!=null){result();return;}
        LinearLayout hero=panel(tint);
        line(hero,"CLIP ANALYSIS",11,onTint,760);gap(hero,10);line(hero,"Understand your pet",30,onTint,730);gap(hero,13);
        line(hero,"Import a short clip to read or hear estimated movement and possible sounds. Optional learning compares the clip with previously confirmed toilet outcomes.",15,onTint,450);gap(hero,19);
        if(!dataError)action(hero,"＋  Import video",true,this::pick);
        gap(page,13);
        LinearLayout guide=panel(surface);line(guide,"A useful clip",19,ink,700);gap(guide,8);
        line(guide,"Use an existing 5–15 second clip recorded with a safe view of your pet. Ask a trusted helper for framing or outcome labels if needed. The app cannot verify your pet is in frame.",14,muted,450);
        gap(page,13); context();
        gap(page,13); training();
    }
    void training(){
        LinearLayout box=panel(card);line(box,"Personalized pattern learning",19,ink,700);gap(box,8);
        int[] n=Learner.counts(data.samples()); String[] word={"Pee","Poop","Neither"};
        LinearLayout grid=row();
        for(int i=0;i<3;i++){
            LinearLayout p=column();p.setGravity(Gravity.CENTER);line(p,Integer.toString(n[i])+(n[i]<Learner.MIN?" / 5":""),21,ink,720);gap(p,5);line(p,word[i],12,muted,600);
            LinearLayout.LayoutParams w=new LinearLayout.LayoutParams(0,-2,1);grid.addView(p,w);
        }
        box.addView(grid);gap(box,12);line(box,"Use separate sessions, varied rooms and similar framing across outcomes. Five per outcome unlocks matching, not proven accuracy.",13,muted,450);
    }
    void context(){
        LinearLayout b=panel(surface);line(b,"Context · optional",19,ink,680);gap(b,8);
        long now=System.currentTimeMillis();long meal=data.last(now,true), toilet=data.last(now,false);
        line(b,"Last meal "+age(now,meal)+"  ·  Last toilet "+age(now,toilet),14,muted,500);gap(b,10);
        two(b,"Log meal",()->addEvent(Dataset.MEAL,System.currentTimeMillis()),"Log toilet",this::toiletDialog);
        gap(b,10);
        Switch x=new Switch(this);x.setText("Use these logs for my next clip");x.setTextColor(ink);x.setTextSize(14);x.setChecked(useRecent);
        x.setOnCheckedChangeListener((v,on)->useRecent=on);b.addView(x,new LinearLayout.LayoutParams(-1,-2));gap(b,5);
        line(b,"Turn this on only if the clip was filmed just now. Leave it off for older clips.",12,muted,460);
    }
    String age(long now,long then){if(then<0)return "not logged";long m=(now-then)/60000;if(m<1)return "just now";if(m<60)return m+"m ago";if(m<1440)return (m/60)+"h ago";return date.format(new Date(then));}
    void result(){
        Dataset.Clip clip=active;
        LinearLayout box=panel(tint);
        line(box,"CLIP RESULT",11,onTint,760);gap(box,9);
        line(box,clip.guess<0?"No reliable match":"Experimental pattern match",30,onTint,740);gap(box,9);
        String summary=summary(clip);
        TextView accessibleSummary=label(summary,17,onTint,540);
        accessibleSummary.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        box.addView(accessibleSummary,new LinearLayout.LayoutParams(-1,-2));
        gap(box,12);action(box,"Speak result",true,()->speech.speak(summary));
        gap(box,8);action(box,"Stop spoken result",false,()->speech.stop());
        gap(box,8);line(box,clip.reason,14,onTint,480);
        if(current!=null&&current.preview!=null&&clip.hash.equals(current.hash)){
            gap(box,14);ImageView view=new ImageView(this);view.setImageBitmap(current.preview);view.setScaleType(ImageView.ScaleType.CENTER_CROP);
            view.setBackground(shape(tint,18,false));view.setClipToOutline(true);view.setContentDescription("Thumbnail of the imported clip");box.addView(view,new LinearLayout.LayoutParams(-1,dp(125)));
        }
        gap(page,12);
        LinearLayout cues=panel(surface);line(cues,"What the clip showed",19,ink,710);gap(cues,10);
        line(cues,clip.frames+" frames · first "+String.format(Locale.US,"%.1f",Math.min(clip.duration,15000)/1000d)+" s analysed",14,muted,520);gap(cues,8);
        String motion=clip.f.motion<.035?"Low":clip.f.motion<.11?"Moderate":"High";
        line(cues,motion+" overall movement. Camera motion can affect this.",14,ink,500);gap(cues,8);line(cues,clip.note,14,ink,480);
        if(clip.contextUsed){gap(cues,8);line(cues,"Timing used: "+since("meal",clip.f.sinceMeal)+" · "+since("toilet",clip.f.sinceToilet),13,muted,520);}
        gap(cues,8);line(cues,"The app doesn’t identify sniffing, circling, or squatting by name.",12,muted,470);
        gap(page,12);
        LinearLayout feedback=panel(card);line(feedback,"What happened next?",19,ink,700);gap(feedback,8);
        String recorded=clip.outcome<0?"Mark what actually happened within about 2 minutes. Choose Neither only when you or a trusted helper confirmed that neither happened. If uncertain, leave it unlabelled.": "Saved: "+(clip.outcome==3?"Both (not used for learning)":Learner.OUTCOMES[clip.outcome])+". Tap again to correct.";
        line(feedback,recorded,13,muted,480);gap(feedback,12);
        two(feedback,"Peed",()->feedback(clip,0),"Pooped",()->feedback(clip,1));gap(feedback,8);
        two(feedback,"Neither",()->feedback(clip,2),"Both",()->feedback(clip,3));
        gap(page,13);
        action(page,"Import another video",true,this::pick);gap(page,8);action(page,"Back to overview",false,()->{active=null;current=null;render();});
    }
    String summary(Dataset.Clip clip){
        return PetSummary.describe(clip.f.motion,clip.note,clip.guess);
    }
    void announceResult(){
        if(active==null)return;
        if(autoSpeak)speech.speak(summary(active));
        else if(root!=null)root.announceForAccessibility("Analysis complete. Result and Speak result button are available.");
    }
    String since(String name,double minutes){return minutes<0?name+" not logged":name+" "+(int)minutes+"m before clip";}
    void history(){
        line(page,"History",32,ink,740);gap(page,8);line(page,"Predictions, confirmed outcomes and routine logs.",14,muted,460);gap(page,15);
        Dataset.Stats s=data.stats();LinearLayout stat=panel(tint);line(stat,"CHECKED ACCURACY",11,onTint,730);gap(stat,9);
        line(stat,s.attempted==0?"Not enough predictions":s.correct+" / "+s.attempted+" correct",24,onTint,720);gap(stat,8);
        line(stat,s.attempted+" of "+s.labelled+" checked clips got a prediction. Uncertain clips don’t count toward accuracy. These were predictions made before feedback, not a clinical validation.",13,onTint,500);
        if(s.attempted>0){gap(stat,8);line(stat,"By actual outcome: pee "+s.right[0]+"/"+s.tested[0]+" · poop "+s.right[1]+"/"+s.tested[1]+" · neither "+s.right[2]+"/"+s.tested[2],12,onTint,510);}
        gap(page,15);line(page,"Clips",21,ink,710);gap(page,8);
        List<Dataset.Clip> list=new ArrayList<>(data.clips.values());list.sort((a,b)->Long.compare(b.created,a.created));
        if(list.isEmpty())line(page,"Your clips will appear here after you import them.",14,muted,480);
        for(Dataset.Clip c:list){
            LinearLayout box=panel(surface);line(box,c.guess<0?"Uncertain":Learner.LABELS[c.guess],16,ink,690);gap(box,6);
            line(box,date.format(new Date(c.created))+" · "+(c.outcome<0?"Not checked":c.outcome==3?"Both":Learner.OUTCOMES[c.outcome]),13,muted,500);gap(box,10);
            two(box,"Open",()->{active=c;current=null;tab=0;render();},"Remove",()->removeClip(c));
            gap(page,7);
        }
        gap(page,14);line(page,"Meals and toilet logs",21,ink,710);gap(page,9);
        List<Dataset.Event> log=new ArrayList<>(data.events.values()); log.sort((a,b)->Long.compare(b.time,a.time));
        if(log.isEmpty())line(page,"No logs yet. Add one on the Analyse tab.",14,muted,450);
        for(Dataset.Event e:log){
            LinearLayout r=row(); TextView v=label(Dataset.EVENTS[e.type]+" · "+date.format(new Date(e.time)),14,muted,520);r.addView(v,new LinearLayout.LayoutParams(0,-2,1));
            r.addView(button("Remove",false,()->removeEvent(e)));page.addView(r);gap(page,6);
        }
    }
    void settings(){
        line(page,"Your data",32,ink,740);gap(page,8);line(page,"Speech, backups and privacy controls.",14,muted,480);gap(page,14);
        LinearLayout accessibility=panel(surface);
        line(accessibility,"Accessibility",20,ink,700);gap(accessibility,9);
        Switch read=new Switch(this);read.setText("Automatically speak new clip results");read.setTextSize(16);read.setTextColor(ink);read.setMinHeight(dp(56));read.setChecked(autoSpeak);
        read.setOnCheckedChangeListener((v,on)->{autoSpeak=on;getPreferences(MODE_PRIVATE).edit().putBoolean("autoSpeak",on).apply();if(!on)speech.stop();});
        accessibility.addView(read,new LinearLayout.LayoutParams(-1,-2));gap(accessibility,8);
        line(accessibility,"Off by default for privacy. Speech uses an installed offline English voice if available. TalkBack can also read the result.",14,muted,500);
        gap(page,14);training();
        gap(page,13);LinearLayout b=panel(surface);line(b,"Back up or export",19,ink,700);gap(b,8);
        line(b,"JSON includes clip features, labels, predictions, and logs. CSV is a readable summary. Original videos aren’t included. Pick a local folder to keep the export offline.",14,muted,500);gap(b,13);
        if(!dataError){action(b,"Export backup · JSON",true,()->savePicker(BACKUP,"application/json","PawSense-backup.json"));gap(b,8);action(b,"Export summary · CSV",false,()->savePicker(CSV,"text/csv","PawSense-summary.csv"));gap(b,8);action(b,"Merge a backup",false,this::restorePicker);}
        gap(page,13);LinearLayout g=panel(card);line(g,"On-device by design",19,ink,700);gap(g,9);
        line(g,"No account, app network permission, camera access, or tracking. The app removes its temporary video copy after analysis. Features and logs stay on this device unless you export them.",14,muted,500);gap(g,9);
        line(g,"MobileNet V3 and YAMNet describe the clip. A local classifier learns from your labels. Neither model can infer your pet’s intent. Different rooms or camera angles may change the result.",14,muted,500);
        gap(g,12);
        if(!dataError)action(g,"Erase all app data",false,()->new AlertDialog.Builder(this).setTitle("Erase all local data?").setMessage("This removes all clips, examples and logs in PawSense. Original videos and exported files are not touched.")
            .setNegativeButton("Cancel",null).setPositiveButton("Erase",(d,w)->erase()).show());
    }
    void pick(){
        if(busy||dataError)return;
        if(data.clips.size()>=Dataset.LIMIT){toast("Storage is full. Back up data and remove some old clips.");return;}
        Intent i=new Intent(Build.VERSION.SDK_INT>=33?"android.provider.action.PICK_IMAGES":Intent.ACTION_OPEN_DOCUMENT);
        i.setType("video/*");if(Build.VERSION.SDK_INT<33)i.addCategory(Intent.CATEGORY_OPENABLE);
        try{startActivityForResult(i,VIDEO);}catch(ActivityNotFoundException e){i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("video/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,VIDEO);}
    }
    void savePicker(int request,String mime,String name){
        if(busy)return;
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType(mime);i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,request);
    }
    void restorePicker(){
        if(busy)return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,RESTORE);
    }
    @Override protected void onActivityResult(int req,int status,Intent intent){
        super.onActivityResult(req,status,intent);
        if(status!=RESULT_OK||intent==null||intent.getData()==null)return;
        Uri u=intent.getData();
        if(req==VIDEO)start(u);
        else if(req==BACKUP||req==CSV)writeExport(u,req);
        else if(req==RESTORE)merge(u);
    }
    void start(Uri u){
        busy=true;phase="Reading your clip…";error="";tab=0;
        final long now=System.currentTimeMillis();final boolean recent=useRecent;useRecent=false;
        final long meal=recent?data.last(now,true):-1, toilet=recent?data.last(now,false):-1;
        render();worker.execute(()->{
            try{
                ClipAnalyzer.Observation o=new ClipAnalyzer(getApplicationContext()).analyze(u,p->runOnUiThread(()->{if(!closed&&busy){phase=p;if(tab==0)render();}}));
                runOnUiThread(()->{if(!closed)loaded(o,now,recent,meal,toilet);});
            }catch(Exception|LinkageError e){
                android.util.Log.e("PawSense","Analysis error",e);
                runOnUiThread(()->{if(!closed){busy=false;error=e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Couldn’t analyse that clip. Try a short gallery MP4.";render();}});
            }
        });
    }
    void loaded(ClipAnalyzer.Observation o,long now,boolean recent,long meal,long toilet){
        boolean duplicate=data.clips.containsKey(o.hash);busy=false;current=o;
        if(duplicate){active=data.clips.get(o.hash);toast("Already analysed. Opened your saved result.");render();announceResult();return;}
        if(data.clips.size()>=Dataset.LIMIT){toast("Storage is full.");render();return;}
        if(meal>=0&&now-meal<=86400000)o.features.sinceMeal=(now-meal)/60000d;
        if(toilet>=0&&now-toilet<=86400000)o.features.sinceToilet=(now-toilet)/60000d;
        Learner.Result r=Learner.predict(o.features,data.samples());
        Dataset.Clip c=new Dataset.Clip();c.hash=o.hash;c.created=now;c.duration=o.duration;c.frames=o.frames;c.guess=r.label;
        c.reason=r.why;c.note=o.audioNote;c.f=o.features;c.recent=recent;c.contextUsed=o.features.sinceMeal>=0||o.features.sinceToilet>=0;
        data.clips.put(c.hash,c);boolean saved=save();if(saved){active=c;}else data.clips.remove(c.hash);render();if(saved)announceResult();
    }
    void feedback(Dataset.Clip c,int outcome){
        int previous=c.outcome;c.outcome=outcome;
        if(!save())c.outcome=previous;else toast(outcome==3?"Both recorded without training":"Outcome saved");
        render();
    }
    void toiletDialog(){
        new AlertDialog.Builder(this).setTitle("What did your pet do just now?").setItems(new String[]{"Pee","Poop","Pee + poop"},(d,w)->addEvent(w+1,System.currentTimeMillis())).setNegativeButton("Cancel",null).show();
    }
    void addEvent(int kind,long timestamp){
        if(dataError||busy)return;
        if(data.events.size()>=Dataset.EVENT_LIMIT){toast("Log is full. Export or remove some old logs.");return;}
        String k=UUID.randomUUID().toString();data.events.put(k,new Dataset.Event(k,timestamp,kind));
        if(!save())data.events.remove(k);else toast("Logged "+Dataset.EVENTS[kind].toLowerCase(Locale.ROOT));render();
    }
    void removeClip(Dataset.Clip c){
        if(busy)return;
        new AlertDialog.Builder(this).setTitle("Remove this clip record?").setMessage("Its feedback will no longer train PawSense. The video in Gallery stays.")
            .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{data.clips.remove(c.hash);if(!save())data.clips.put(c.hash,c);else if(active==c){active=null;current=null;}render();}).show();
    }
    void removeEvent(Dataset.Event e){
        if(busy)return;
        new AlertDialog.Builder(this).setTitle("Remove this log?").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{data.events.remove(e.id);if(!save())data.events.put(e.id,e);render();}).show();
    }
    void erase(){
        if(busy)return;
        Map<String,Dataset.Clip> c=new LinkedHashMap<>(data.clips);Map<String,Dataset.Event> e=new LinkedHashMap<>(data.events);
        data.clips.clear();data.events.clear();
        if(save()){active=null;current=null;toast("Local data erased");}else{data.clips.putAll(c);data.events.putAll(e);}
        render();
    }
    boolean save(){
        try{data.save();return true;}catch(Exception e){android.util.Log.e("PawSense","Save error",e);toast("Couldn’t save changes.");return false;}
    }
    void writeExport(Uri uri,int request){
        try{
            String body=request==CSV?csv():data.serialize();
            worker.execute(()->{
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException("Couldn’t open destination.");out.write(body.getBytes(StandardCharsets.UTF_8));
                    runOnUiThread(()->{if(!closed)toast("Export saved");});
                }catch(Exception e){runOnUiThread(()->{if(!closed)toast("Couldn’t write the export.");});}
            });
        }catch(Exception e){toast("Couldn’t prepare the export.");}
    }
    String csv(){
        StringBuilder s=new StringBuilder("type,time_utc_ms,clip_sha256,prediction,outcome,frames,mean_motion,minutes_since_meal,minutes_since_toilet\n");
        for(Dataset.Clip c:data.clips.values()){
            s.append("clip,").append(c.created).append(',').append(c.hash).append(',').append(c.guess<0?"uncertain":Learner.LABELS[c.guess]).append(',')
             .append(c.outcome<0?"":c.outcome==3?"both":Learner.OUTCOMES[c.outcome]).append(',').append(c.frames).append(',').append(c.f.motion).append(',')
             .append(c.f.sinceMeal<0?"":c.f.sinceMeal).append(',').append(c.f.sinceToilet<0?"":c.f.sinceToilet).append('\n');
        }
        for(Dataset.Event e:data.events.values())s.append("log,").append(e.time).append(",,,").append(Dataset.EVENTS[e.type]).append(",,,,\n");
        return s.toString();
    }
    void merge(Uri uri){
        worker.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                String raw=Dataset.readBounded(in);Dataset check=new Dataset(new File(getCacheDir(),"unused-validation"));check.parse(raw,false);
                runOnUiThread(()->{if(!closed)new AlertDialog.Builder(this).setTitle("Merge this backup?").setMessage(check.clips.size()+" clips and "+check.events.size()+" logs in the file. Existing records won’t be overwritten.").setNegativeButton("Cancel",null).setPositiveButton("Merge",(d,w)->mergeConfirmed(raw)).show();});
            }catch(Exception e){runOnUiThread(()->{if(!closed)toast("Couldn’t read this PawSense backup.");});}
        });
    }
    void mergeConfirmed(String raw){
        if(busy)return;
        Set<String> c=new HashSet<>(data.clips.keySet()), e=new HashSet<>(data.events.keySet());
        try{
            int n=data.parse(raw,true);
            if(save())toast(n+" new records added");else{data.clips.keySet().retainAll(c);data.events.keySet().retainAll(e);}
        }catch(Exception ex){toast(ex instanceof IOException?ex.getMessage():"Couldn’t merge this file.");}
        render();
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
}
