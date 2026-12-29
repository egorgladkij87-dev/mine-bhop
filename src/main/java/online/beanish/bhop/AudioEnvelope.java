package online.beanish.bhop;
final class AudioEnvelope {
 static double rise(double current,double speed,double cap,int ticks){
  double target=cap>0?Math.max(0,Math.min(1,speed/cap)):0;
  if(!Double.isFinite(current))current=0;
  if(ticks<=0)return target;
  double step=1.0/ticks;return Math.max(0,Math.min(1,current+Math.max(-step,Math.min(step,target-current))));
 }
 static double fade(double initial,int elapsed,int ticks){return ticks<=0?0:Math.max(0,Math.min(1,initial))*(1-Math.min(1,Math.max(0,elapsed)/(double)ticks));}
}
