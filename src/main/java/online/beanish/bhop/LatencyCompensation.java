package online.beanish.bhop;

/** Small, bounded timing adjustments for players on higher-latency connections. */
final class LatencyCompensation {
 private LatencyCompensation() {}

 /**
  * Estimate the one-way input delay from the reported round-trip ping.
  * One extra server tick is granted per roughly 100 ms of RTT.
  */
 static int graceTicks(int pingMillis,int maximumTicks) {
  if(maximumTicks<=0||pingMillis<=0)return 0;
  int estimated=(pingMillis+99)/100;
  return Math.min(maximumTicks,estimated);
 }

 static boolean withinGrace(int currentTick,int lastConfirmedJumpTick,int graceTicks) {
  if(lastConfirmedJumpTick<0||graceTicks<=0)return false;
  int elapsed=currentTick-lastConfirmedJumpTick;
  return elapsed>=0&&elapsed<=graceTicks;
 }

}
