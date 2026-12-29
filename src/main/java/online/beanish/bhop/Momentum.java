package online.beanish.bhop;
final class Momentum {
 static final double MAX_JUMP_RISE=1.49;
 static double jumpVertical(double y,double takeoffY,double velocity){
  if(velocity<=0)return velocity;
  return Math.min(.42,lift(y,takeoffY+MAX_JUMP_RISE,velocity));
 }
 static double launch(double current,int hops,double gain,double cap,double firstRatio){
  if(!Double.isFinite(current)||current<0)return 0;
  if(hops>=2)return cap;
  double first=cap*firstRatio;return Math.min(first,current+Math.min(gain,first*.15));
 }
 static double lift(double y,double top,double vertical){return Math.min(vertical,Math.max(0,top-y));}
 static double angle(double radians){return Math.atan2(Math.sin(radians),Math.cos(radians));}
 static double turn(double current,double desired,double limit){double delta=angle(desired-current);return angle(current+Math.max(-limit,Math.min(limit,delta)));}
 static double air(double current,double target,double gain){return Math.min(target,current+gain);}
 static double speed(double current, double previous, boolean chain, double gain, double cap) {
  if (!Double.isFinite(current) || !Double.isFinite(previous)) return 0;
  return Math.min(cap, Math.max(current, chain ? previous : current) + gain);
 }
}
