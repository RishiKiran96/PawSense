package io.bonnielyser;

import java.util.*;

final class Learner {
    static final int URINE=0, STOOL=1, NEITHER=2, UNKNOWN=-1;
    static final int N_VISION=1024, N_AUDIO=521, MIN=5;
    static final String[] LABELS={"Pee likely","Poop likely","Neither likely"};
    static final String[] OUTCOMES={"Peed","Pooped","Neither"};
    static class Features {
        float[] vision, sound;
        float motion;
        double sinceMeal=-1,sinceToilet=-1;
    }
    static class Sample {
        final Features features; final int label;
        Sample(Features f,int label){features=f;this.label=label;}
    }
    static class Result {
        final int label;
        final String why;
        final int[] counts;
        Result(int label,String why,int[] counts){this.label=label;this.why=why;this.counts=counts;}
    }
    static int[] counts(List<Sample> s) {
        int[] n=new int[3];
        for(Sample e:s)if(e.label>=0&&e.label<3)n[e.label]++;
        return n;
    }
    static double cosineDistance(float[] a,float[] b) {
        double xy=0,xx=0,yy=0;
        for(int j=0;j<a.length;j++){xy+=a[j]*b[j];xx+=a[j]*a[j];yy+=b[j]*b[j];}
        if(xx<1e-10||yy<1e-10)return 1;
        return Math.max(0,Math.min(2,1-xy/Math.sqrt(xx*yy)));
    }
    static double timeGap(double a,double b) {
        return Math.min(1,Math.abs(Math.log1p(a)-Math.log1p(b))/3);
    }
    static double distance(Features a,Features b) {
        double d=.83*cosineDistance(a.vision,b.vision)+.10*Math.min(1,Math.abs(a.motion-b.motion)*5), w=.93;
        if(a.sound!=null&&b.sound!=null){d+=.07*cosineDistance(a.sound,b.sound);w+=.07;}
        if(a.sinceMeal>=0&&b.sinceMeal>=0){d+=.035*timeGap(a.sinceMeal,b.sinceMeal);w+=.035;}
        if(a.sinceToilet>=0&&b.sinceToilet>=0){d+=.035*timeGap(a.sinceToilet,b.sinceToilet);w+=.035;}
        return d/w;
    }
    static Result predict(Features query,List<Sample> examples) {
        int[] n=counts(examples);
        for(int k:n)if(k<MIN)return new Result(UNKNOWN,"Learning your pet’s cues. Add at least 5 separate confirmed clips per outcome.",n);
        ArrayList<ArrayList<Double>> ds=new ArrayList<>();
        for(int k=0;k<3;k++)ds.add(new ArrayList<>());
        for(Sample e:examples)if(e.label>=0&&e.label<3)ds.get(e.label).add(distance(query,e.features));
        double[] averages=new double[3];
        for(int k=0;k<3;k++){
            Collections.sort(ds.get(k));
            averages[k]=(ds.get(k).get(0)+ds.get(k).get(1)+ds.get(k).get(2))/3;
        }
        Integer[] rank={0,1,2}; Arrays.sort(rank,Comparator.comparingDouble(k->averages[k]));
        int best=rank[0]; double near=averages[best], next=averages[rank[1]];
        if(near>.24)return new Result(UNKNOWN,"This clip doesn’t closely resemble your pet’s confirmed examples.",n);
        if(next-near<.018||near>next*.78)return new Result(UNKNOWN,"The closest confirmed outcomes look too similar to call.",n);
        return new Result(best,"Closest to your pet’s past confirmed "+OUTCOMES[best].toLowerCase(Locale.ROOT)+" clips. This is a pattern match, not a diagnosis.",n);
    }
}
