package io.bonnielyser;
import java.util.*;
public class LearnerTest {
 static void check(boolean yes,String reason){if(!yes)throw new AssertionError(reason);}
 static Learner.Features f(int axis,float minor){
   Learner.Features f=new Learner.Features();f.vision=new float[1024];f.vision[axis]=1;f.vision[12]=minor;return f;
 }
 public static void main(String[] args){
   List<Learner.Sample> set=new ArrayList<>();
   check(Learner.predict(f(1,0),set).label==-1,"cold start abstains");
   for(int k=0;k<3;k++)for(int i=0;i<5;i++)set.add(new Learner.Sample(f(k,i*.01f),k));
   for(int k=0;k<3;k++)check(Learner.predict(f(k,.025f),set).label==k,"well-separated class "+k);
   Learner.Features tie=f(1,0); tie.vision[2]=1;
   check(Learner.predict(tie,set).label==-1,"tie abstains");
   check(Learner.predict(f(17,0),set).label==-1,"dissimilar clip abstains");
   set.remove(0);check(Learner.predict(f(1,.03f),set).label==-1,"minority class threshold");
   Learner.Features a=f(1,0),b=f(1,0);a.sinceMeal=15;b.sinceMeal=15;
   check(Learner.distance(a,b)<1e-6,"identical context");b.sinceMeal=120;
   check(Learner.distance(a,b)>0 && Learner.distance(a,b)<.05,"context cannot dominate");
   b.sinceMeal=-1;check(Learner.distance(a,b)<1e-6,"missing context not punished");
   check(Double.isFinite(Learner.distance(a,b)),"missing audio handled");
   System.out.println("PASS: cold start, all 3 labels, tie, OOD, label count, context, missing audio");
 }
}
