package online.beanish.bhop;
public class MomentumTest {
 public static void main(String[] args){
  check(Momentum.speed(.3,.8,true,.075,1)==.875,"chain preserves momentum");
  check(Momentum.speed(.3,.8,false,.075,1)==.375,"broken chain resets");
  check(Momentum.speed(.99,.99,true,.075,1)==1,"speed cap");
  check(Momentum.speed(Double.NaN,0,true,.1,1)==0,"nonfinite guard");
  double n=.3;for(int i=0;i<100;i++)n=Momentum.speed(.3,n,true,.075,1);check(n==1,"bounded repeated hops");
  double first=Momentum.launch(.3,1,1.5,1.75,.6);check(first<1.75,"first jump cannot reach cap even with high gain");
  check(Momentum.launch(.3,2,.2,1.75,.6)==1.75,"second jump reaches maximum");
  check(Momentum.air(.3,.8,.05)>.3,"airborne acceleration");
  check(Momentum.air(.79,.8,.05)==.8,"air boost does not overshoot");
  check(Momentum.launch(Double.NaN,1,.2,1,.6)==0,"invalid launch rejected");
  check(AudioEnvelope.rise(0,1,1,20)==.05,"soft initial music gain");
  double gain=0;for(int i=0;i<30;i++)gain=AudioEnvelope.rise(gain,.6,1,20);check(Math.abs(gain-.6)<1e-8,"gain follows speed ratio");
  for(int i=0;i<20;i++)gain=AudioEnvelope.rise(gain,1,1,20);check(gain==1,"maximum speed can reach full gain");
  check(AudioEnvelope.fade(.8,10,20)==.4,"linear fade out midpoint");
  check(AudioEnvelope.fade(.8,20,20)==0&&AudioEnvelope.fade(.8,100,20)==0,"fade completes without negative volume");
  check(Math.abs(Momentum.turn(0,Math.PI/2,.1)-.1)<1e-8,"facing turns gradually");
  check(Momentum.turn(0,Math.PI/2,.2)>Momentum.turn(0,Math.PI/2,.1),"matching strafe turns faster");
  check(Math.abs(Momentum.angle(Math.toRadians(-358))-Math.toRadians(2))<1e-8,"yaw wrap takes shortest direction");
  check(Momentum.air(.3,.6,.075)>Momentum.air(.3,.6,.05),"strafe adds airborne acceleration");
  check(Momentum.air(.59,.6,.075)==.6,"strafe respects jump speed cap");
  check(Momentum.lift(10.9,11,.3)<.101,"step ascent stops at obstacle top");
  check(Momentum.lift(11,11,.3)==0,"no excess upward boost above obstacle");
  check(Momentum.jumpVertical(64,64,3)==.42,"BHop cannot launch harder than a normal jump");
  check(Math.abs(Momentum.jumpVertical(65.4,64,.42)-.09)<1e-9,"a midair boost stays below 1.5 blocks");
  check(Momentum.jumpVertical(65.49,64,.42)==0,"repeated boosts cannot gain altitude at the ceiling");
  check(Momentum.jumpVertical(65.49,64,-.2)==-.2,"falling is unchanged at the ceiling");
  check(LatencyCompensation.graceTicks(0,6)==0,"no grace at zero ping");
  check(LatencyCompensation.graceTicks(120,6)==2,"120 ms ping gets two compensation ticks");
  check(LatencyCompensation.graceTicks(300,6)==3,"300 ms ping gets three compensation ticks");
  check(LatencyCompensation.graceTicks(1200,6)==6,"latency compensation is capped");
  check(LatencyCompensation.withinGrace(102,100,2),"recent jump input remains valid during grace");
  check(!LatencyCompensation.withinGrace(103,100,2),"jump input grace expires");
  check(!LatencyCompensation.withinGrace(99,100,2),"older tick cannot be treated as recent");
  System.out.println("33 movement/audio/latency checks passed");
 }
 static void check(boolean v,String label){if(!v)throw new AssertionError(label);}
}
