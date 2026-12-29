package online.beanish.bhop;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.command.*;
import org.bukkit.util.Vector;
import org.bukkit.persistence.PersistentDataType;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.nio.file.*;

public final class BHop extends JavaPlugin implements Listener,CommandExecutor,TabCompleter {
 private final Map<UUID,State> states=new ConcurrentHashMap<>();
 private final Map<UUID,Input> inputs=new ConcurrentHashMap<>();
 private final Set<UUID> disabled=ConcurrentHashMap.newKeySet();
 private final Map<UUID,Fade> fades=new ConcurrentHashMap<>();
 private BHopHud hud;private ClaimRules claims;
 private volatile Settings settings;private volatile Nbs.Song music;private NamespacedKey silenceKey;
 private record Settings(boolean enabled,double gain,double cap,int window,double air,double first,boolean step,boolean music,boolean quiet,int fadeIn,int fadeOut,int repeatWait,double strafe,double turn,double assistedTurn,boolean latencyCompensation,int maxLatencyTicks,int maxClientMotionPing) {}
 private static final String[] SOUNDS={"harp","bass","basedrum","snare","hat","guitar","flute","bell","chime","xylophone","iron_xylophone","cow_bell","didgeridoo","bit","banjo","pling","trumpet","trumpet_exposed","trumpet_weathered","trumpet_oxidized"};
 private static final class State {
  final Player player;final boolean originalSilent;int lastJump,lastActualJump=-10000,lastJumpInputTick=-10000,groundTicks,lastStep=-10000,hops,observedTick=-10000,stepUntil=-10000,lastVerticalTick=-10000,wallUntil=-10000,lastWall=-10000,lastTerrainTick=-10000,naturalStepUntil=-10000;double speed,target,vertical,observedY,takeoffY,musicPosition,musicGain,stepTop=Double.NEGATIVE_INFINITY;int musicIndex,musicRepeatWait=-1;long epoch;Vector direction,wallNormal;ScheduledTask task;boolean muted,smoothStep;final Set<String> musicSounds=new HashSet<>();
  State(Player p){player=p;originalSilent=p.isSilent();}
 }
 public void onEnable(){hud=new BHopHud(this);silenceKey=new NamespacedKey(this,"original_silent");saveDefaultConfig();loadSettings();claims=new ClaimRules(this);getServer().getPluginManager().registerEvents(this,this);getCommand("bhop").setExecutor(this);getCommand("bhop").setTabCompleter(this);for(Player p:Bukkit.getOnlinePlayers())p.getScheduler().run(this,t->recover(p),null);}
 public void onDisable(){if(claims!=null)claims.close();for(State s:states.values()){if(s.task!=null)s.task.cancel();if(Bukkit.isOwnedByCurrentRegion(s.player))cleanup(s,false);}for(Fade f:fades.values()){if(f.task!=null)f.task.cancel();if(Bukkit.isOwnedByCurrentRegion(f.state.player))stopMusic(f.state);}fades.clear();states.clear();inputs.clear();disabled.clear();}
 private double number(String key,double fallback,double min,double max){double n=getConfig().getDouble(key,fallback);return Double.isFinite(n)?Math.max(min,Math.min(max,n)):fallback;}
 private void loadSettings(){settings=new Settings(getConfig().getBoolean("enabled",true),number("boost-per-jump",4,0,60)/20,number("maximum-speed",20,1,60)/20,Math.max(1,Math.min(10,getConfig().getInt("landing-window-ticks",4))),number("air-boost-per-tick",1,0,20)/20,number("first-jump-speed-ratio",.6,.1,.9),getConfig().getBoolean("boost-over-one-block",true),getConfig().getBoolean("play-music-while-bhopping",true),getConfig().getBoolean("silent-after-second-jump",getConfig().getBoolean("silent-after-first-jump",true)),(int)number("music-fade-in-ticks",20,0,200),(int)number("music-fade-out-ticks",40,0,200),(int)Math.ceil(number("time-wait-before-repeat",0,0,3600)*20),number("strafe-air-boost-per-tick",.5,0,20)/20,number("turn-degrees-per-tick",4,.1,45),number("assisted-turn-degrees-per-tick",10,.1,90),getConfig().getBoolean("latency-compensation.enabled",true),(int)number("latency-compensation.max-extra-ticks",6,0,10),(int)number("latency-compensation.max-client-motion-ping-ms",80,0,500));
  music=null;if(settings.music)try{
   String configured=getConfig().getString("music-file","bhop.nbs");
   // The former MusicBox-relative default now uses the self-contained song and local override.
   boolean legacy=configured.equals("../MusicBox/songs/bhop!.nbs");
   Path path=getDataFolder().toPath().resolve(legacy?"bhop.nbs":configured).normalize();
   if(Files.isRegularFile(path)){if(Files.size(path)>16*1024*1024)throw new IllegalArgumentException("Music exceeds 16MiB");music=Nbs.parse(Files.readAllBytes(path));}
   else try(var bundled=getResource("BHop!.nbs")){if(bundled==null)throw new IllegalArgumentException("Bundled BHop!.nbs is missing");byte[] bytes=bundled.readNBytes(16*1024*1024+1);if(bytes.length>16*1024*1024)throw new IllegalArgumentException("Bundled music exceeds 16MiB");music=Nbs.parse(bytes);}
  }catch(Exception e){getLogger().warning("Cannot load BHop music: "+e.getMessage());}

 }
 private Input input(Player p){return inputs.getOrDefault(p.getUniqueId(),p.getCurrentInput());}
 private int latencyGraceTicks(Player p){return settings.latencyCompensation?LatencyCompensation.graceTicks(p.getPing(),settings.maxLatencyTicks):0;}
 private int landingWindowTicks(Player p){return settings.window+latencyGraceTicks(p);}
 private boolean useClientVerticalObservation(Player p){return !settings.latencyCompensation||LatencyCompensation.useClientVerticalObservation(p.getPing(),settings.maxClientMotionPing);}
 private boolean jumpHeld(Player p,State s){
  Input current=input(p);int tick=p.getTicksLived();
  if(current.isJump()){s.lastJumpInputTick=tick;return true;}
  return LatencyCompensation.withinGrace(tick,s.lastJumpInputTick,latencyGraceTicks(p));
 }
 private boolean eligible(Player p,State s){Input i=input(p);boolean continuation=s!=null&&(i.isForward()||p.isSneaking()||i.isSneak())&&jumpHeld(p,s);return settings.enabled&&claims.allowed(p,p.getLocation())&&!disabled.contains(p.getUniqueId())&&p.hasPermission("bhop.use")&&(p.isSprinting()||continuation)&&!p.isInsideVehicle()&&!p.isFlying()&&!p.isGliding()&&!p.isSwimming()&&!p.isInWater()&&!p.isDead()&&p.getGameMode()!=GameMode.SPECTATOR;}
 private void recover(Player p){Integer original=p.getPersistentDataContainer().get(silenceKey,PersistentDataType.INTEGER);if(original!=null){setSilent(p,original!=0);p.getPersistentDataContainer().remove(silenceKey);}}
 private void mute(State s){if(!s.muted){s.player.getPersistentDataContainer().set(silenceKey,PersistentDataType.INTEGER,s.originalSilent?1:0);setSilent(s.player,true);s.muted=true;}}
 private boolean silenceWarning;
 private void setSilent(Player p,boolean silent){p.setSilent(silent);try{SelfSilence.send(p,silent);}catch(ReflectiveOperationException|LinkageError ex){if(!silenceWarning){silenceWarning=true;getLogger().warning("Cannot immediately synchronize self silence: "+ex.getClass().getSimpleName());}}}
 // Stop future notes only: Minecraft stop-sound packets cannot distinguish another plugin's notes using the same sound ID.
 private void stopNotes(State s){s.musicSounds.clear();}
 private void stopMusic(State s){hud.hide(s.player);stopNotes(s);}
 private void cleanup(State s,boolean fade){hud.hide(s.player);s.epoch++;if(s.task!=null)s.task.cancel();if(s.muted){setSilent(s.player,s.originalSilent);s.player.getPersistentDataContainer().remove(silenceKey);}if(fade&&settings.music&&hud.enabled(s.player,false)&&music!=null&&s.musicGain>0&&!s.musicSounds.isEmpty()&&settings.fadeOut>0&&s.player.isOnline()&&!s.player.isDead()){
   cancelFade(s.player,true);Fade f=new Fade(s,music,settings.fadeOut);fades.put(s.player.getUniqueId(),f);f.task=s.player.getScheduler().runAtFixedRate(this,t->f.tick(),()->fades.remove(s.player.getUniqueId(),f),1,1);
  }else stopMusic(s);
 }
 private void cancelFade(Player p,boolean stop){Fade f=fades.remove(p.getUniqueId());if(f!=null){if(f.task!=null)f.task.cancel();if(stop)stopMusic(f.state);}}
 private void reset(Player p){reset(p,true);}
 private void reset(Player p,boolean fade){State s=states.remove(p.getUniqueId());if(s!=null)cleanup(s,fade);if(!fade)cancelFade(p,true);}
 private final class Fade {
  final State state;final Nbs.Song song;final int length;final double initial;int elapsed;ScheduledTask task;
  Fade(State state,Nbs.Song song,int length){this.state=state;this.song=song;this.length=length;initial=state.musicGain;}
  void tick(){Player p=state.player;if(fades.get(p.getUniqueId())!=this){if(task!=null)task.cancel();return;}if(!p.isOnline()||p.isDead()||!claims.allowed(p,p.getLocation())||!hud.enabled(p,false)||states.containsKey(p.getUniqueId())){cancelFade(p,true);return;}state.musicGain=AudioEnvelope.fade(initial,++elapsed,length);if(state.musicGain<=0){cancelFade(p,true);return;}music(p,state,song);display(state,true);}
 }
 @EventHandler(priority=EventPriority.MONITOR) public void input(PlayerInputEvent e){
  Player p=e.getPlayer();inputs.put(p.getUniqueId(),e.getInput());State s=states.get(p.getUniqueId());
  // Input packets arrive later on high-ping connections. Record confirmed presses,
  // but do not tear down the movement state on the first release snapshot.
  if(s!=null&&e.getInput().isJump())s.lastJumpInputTick=p.getTicksLived();
 }
 @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void jump(PlayerJumpEvent e){
  Player p=e.getPlayer();if(!claims.allowed(p,e.getTo())){reset(p,false);return;}State s=states.get(p.getUniqueId());if(!eligible(p,s)){reset(p);return;}
  Vector delta=e.getTo().toVector().subtract(e.getFrom().toVector());double speed=Math.hypot(delta.getX(),delta.getZ());if(speed<.05)return;
  int tick=p.getTicksLived();if(s!=null&&s.lastActualJump==tick)return;boolean chain=s!=null&&tick-s.lastJump>=0&&tick-s.lastJump<=80&&s.groundTicks<=landingWindowTicks(p);
  if(!chain){Fade resume=fades.remove(p.getUniqueId());if(resume!=null&&resume.task!=null)resume.task.cancel();reset(p,false);s=new State(p);if(resume!=null){s.musicPosition=resume.state.musicPosition;s.musicIndex=resume.state.musicIndex;s.musicRepeatWait=resume.state.musicRepeatWait;s.musicGain=resume.state.musicGain;s.musicSounds.addAll(resume.state.musicSounds);}states.put(p.getUniqueId(),s);}
  boolean climbing=chain&&Double.isFinite(s.stepTop)&&tick<=s.stepUntil&&p.getY()<s.stepTop;
  if(!climbing){s.stepTop=Double.NEGATIVE_INFINITY;s.takeoffY=e.getFrom().getY();}s.hops=chain?s.hops+1:1;s.lastJump=tick;s.lastActualJump=tick;s.lastJumpInputTick=tick;s.groundTicks=0;s.direction=new Vector(delta.getX()/speed,0,delta.getZ()/speed);
  // PlayerJumpEvent#getTo() is a client-reported position, not a jump-arc sample.
  // At higher RTT it can describe a later point in the ascent, so never use its Y delta
  // as the takeoff velocity. Keep the same vanilla jump impulse used by the original cap.
  s.vertical=climbing?Momentum.lift(p.getY(),s.stepTop,Math.max(s.vertical,.42)):.42;
  s.vertical=Momentum.jumpVertical(p.getY(),s.takeoffY,s.vertical);s.lastVerticalTick=tick;s.observedY=0;s.observedTick=tick-2;
  s.target=s.hops>=2?settings.cap:settings.cap*settings.first;
  if(!climbing)s.speed=Momentum.launch(speed,s.hops,settings.gain,settings.cap,settings.first);
  if(settings.quiet&&s.hops>=2)mute(s);
  if(s.task==null){State active=s;s.task=p.getScheduler().runAtFixedRate(this,t->tick(active),null,1,1);}
 }
 private void tick(State s){Player p=s.player;if(states.get(p.getUniqueId())!=s)return;if(!claims.allowed(p,p.getLocation())){reset(p,false);return;}int tick=p.getTicksLived();
  if(!eligible(p,s)||!jumpHeld(p,s)||tick-s.lastJump>80){reset(p);return;}
  if(!p.isSprinting()&&input(p).isForward()&&!p.isSneaking()&&!input(p).isSneak()&&(p.getFoodLevel()>6||p.getGameMode()==GameMode.CREATIVE))p.setSprinting(true);
  if(!step(p,s))wall(p,s);
  if(settings.quiet&&(s.hops>=2||p.isOnGround()&&tick-s.lastActualJump>=4))mute(s);
  // Vanilla does not auto-repeat held jumps while sneaking. Continue an existing chain server-side.
  if(p.isOnGround()&&tick>s.stepUntil&&(p.isSneaking()||input(p).isSneak())&&jumpHeld(p,s)&&tick-s.lastActualJump>=8&&s.direction!=null){
   Location from=p.getLocation(),to=from.clone().add(s.direction.getX()*s.speed,.42,s.direction.getZ()*s.speed);
   PlayerJumpEvent hop=new PlayerJumpEvent(p,from,to);Bukkit.getPluginManager().callEvent(hop);
   if(!hop.isCancelled()&&states.get(p.getUniqueId())==s&&s.lastJump==tick){s.stepUntil=tick+2;p.setVelocity(new Vector(s.direction.getX()*s.speed,Momentum.jumpVertical(p.getY(),s.takeoffY,.42),s.direction.getZ()*s.speed));}
  }
  if(p.isOnGround()&&tick>s.stepUntil&&tick>s.naturalStepUntil){if(tick-s.lastTerrainTick<=6)s.groundTicks=0;else if(++s.groundTicks>landingWindowTicks(p)){reset(p);return;}}
  else{s.groundTicks=0;Input controls=input(p);int sideways=(controls.isRight()?1:0)-(controls.isLeft()?1:0);if(!p.isOnGround()&&tick>s.wallUntil&&!(Double.isFinite(s.stepTop)&&tick<=s.stepUntil&&p.getY()<s.stepTop))s.speed=Momentum.air(s.speed,s.target,settings.air+(controls.isForward()&&sideways!=0?settings.strafe:0));
   if(s.direction!=null){double current=Math.atan2(-s.direction.getX(),s.direction.getZ());double facing=Math.toRadians(p.getLocation().getYaw());double wish=facing+Math.toRadians(sideways*45);double difference=Momentum.angle(wish-current);boolean assisted=sideways!=0&&Math.signum(difference)==sideways;double next=Momentum.turn(current,wish,Math.toRadians(assisted?settings.assistedTurn:settings.turn));s.direction=new Vector(-Math.sin(next),0,Math.cos(next));}
   if(p.isOnGround()&&tick<=s.naturalStepUntil&&s.lastVerticalTick<tick){s.vertical=0;s.lastVerticalTick=tick;}
   if(s.lastVerticalTick<tick){boolean trustClientMotion=useClientVerticalObservation(p);double previous=tick>s.stepUntil&&trustClientMotion&&s.observedTick>=tick-1?s.observedY:s.vertical;s.vertical=(previous-.08)*.98;s.lastVerticalTick=tick;}
   if(Double.isFinite(s.stepTop)&&tick<=s.stepUntil&&s.vertical>0)s.vertical=Momentum.lift(p.getY(),s.stepTop,s.vertical);
   s.vertical=Momentum.jumpVertical(p.getY(),s.takeoffY,s.vertical);
   double horizontal=s.speed;
   // Keep stored momentum while rising beside the obstacle instead of driving into its face.
   if(!s.smoothStep&&tick<=s.stepUntil&&p.getY()<s.stepTop)horizontal=Math.min(horizontal,.06);
   if(s.direction!=null){Vector velocity=new Vector(s.direction.getX()*horizontal,s.vertical,s.direction.getZ()*horizontal);
    if(tick<=s.wallUntil&&s.wallNormal!=null){double into=velocity.dot(s.wallNormal);if(into<0)velocity.subtract(s.wallNormal.clone().multiply(into));velocity.add(s.wallNormal.clone().multiply(.08));}
    p.setVelocity(velocity);
   }}
  if(settings.music&&hud.enabled(p,false)&&music!=null){s.musicGain=AudioEnvelope.rise(s.musicGain,s.speed,settings.cap,settings.fadeIn);music(p,s,music);}
  display(s,false);
 }
 @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void move(PlayerMoveEvent e){Player p=e.getPlayer();if(!claims.allowed(p,e.getTo())){reset(p,false);return;}State s=states.get(p.getUniqueId());if(s==null)return;
  if(!eligible(p,s)){reset(p);return;}Vector delta=e.getTo().toVector().subtract(e.getFrom().toVector());if(e.hasChangedPosition()){s.observedY=delta.getY();s.observedTick=p.getTicksLived();if(delta.getY()>.01&&delta.getY()<=1.001&&Math.hypot(delta.getX(),delta.getZ())>.01){s.lastTerrainTick=p.getTicksLived();s.lastJump=s.lastTerrainTick;s.groundTicks=0;}}step(p,s);
 }
 private boolean step(Player p,State s){
  if(!settings.step||s.direction==null||!jumpHeld(p,s)||s.speed<=0||p.getTicksLived()==s.lastStep||p.getTicksLived()-s.lastStep<12&&p.getY()<s.stepTop-.03)return false;
  Location loc=p.getLocation();Vector dir=s.direction.clone();World w=p.getWorld();double distance=Math.min(.9,Math.max(.45,s.speed));var path=p.getBoundingBox().clone().expandDirectional(dir.clone().multiply(distance));double top=Double.NEGATIVE_INFINITY,nearest=Double.POSITIVE_INFINITY;boolean smooth=false;
  for(int x=(int)Math.floor(path.getMinX());x<=Math.floor(path.getMaxX());x++)for(int z=(int)Math.floor(path.getMinZ());z<=Math.floor(path.getMaxZ());z++){
   if(!w.isChunkLoaded(x>>4,z>>4)||!Bukkit.isOwnedByCurrentRegion(new Location(w,x,loc.getY(),z)))return false;
   for(int y=(int)Math.floor(loc.getY());y<=Math.floor(loc.getY()+1.01);y++){var b=w.getBlockAt(x,y,z);if(b.isPassable())continue;for(var local:b.getCollisionShape().getBoundingBoxes()){var box=local.clone().shift(x,y,z);if(!box.overlaps(path)||box.getMaxY()<=loc.getY()+.05)continue;double contact=contactDistance(p.getBoundingBox(),box,dir);if(contact<nearest-.01){nearest=contact;top=box.getMaxY();smooth=b.getBlockData() instanceof org.bukkit.block.data.type.Stairs||b.getBlockData() instanceof org.bukkit.block.data.type.Slab;}else if(Math.abs(contact-nearest)<=.01){top=Math.max(top,box.getMaxY());smooth&=b.getBlockData() instanceof org.bukkit.block.data.type.Stairs||b.getBlockData() instanceof org.bukkit.block.data.type.Slab;}}}
  }
  double rise=top-loc.getY();if(!Double.isFinite(rise)||rise<=.05||rise>1.001||!clear(w,p.getBoundingBox().clone().shift(0,rise+.02,0)))return false;
  s.wallUntil=p.getTicksLived()-1;s.wallNormal=null;
  // Vanilla can step these low rises directly. Do not turn every stair half into a slow wall lift.
  if(rise<=.6001){s.lastStep=p.getTicksLived();s.lastTerrainTick=s.lastStep;s.lastJump=s.lastStep;s.groundTicks=0;s.naturalStepUntil=s.lastStep+2;s.stepUntil=s.lastStep-1;s.stepTop=Double.NEGATIVE_INFINITY;s.smoothStep=true;return true;}
  double liftBase=p.isOnGround()?loc.getY():s.takeoffY;
  if(top+.001>liftBase+Momentum.MAX_JUMP_RISE)return false;
  s.takeoffY=liftBase;
  s.lastStep=p.getTicksLived();s.lastTerrainTick=s.lastStep;s.lastJump=s.lastStep;s.groundTicks=0;s.stepUntil=s.lastStep+12;s.stepTop=top+.001;s.smoothStep=smooth;if(!smooth)s.speed*=.95;s.vertical=Momentum.jumpVertical(loc.getY(),s.takeoffY,rise+.001);s.lastVerticalTick=s.lastStep;double horizontal=smooth?s.speed:Math.min(s.speed,.06);p.setVelocity(new Vector(dir.getX()*horizontal,s.vertical,dir.getZ()*horizontal));return true;
 }
 private static double contactDistance(org.bukkit.util.BoundingBox player,org.bukkit.util.BoundingBox block,Vector direction){
  double near=0,far=Double.POSITIVE_INFINITY;
  double[] low={block.getMinX()-player.getMaxX(),block.getMinZ()-player.getMaxZ()},high={block.getMaxX()-player.getMinX(),block.getMaxZ()-player.getMinZ()},d={direction.getX(),direction.getZ()};
  for(int axis=0;axis<2;axis++){if(Math.abs(d[axis])<1e-9){if(low[axis]>0||high[axis]<0)return Double.POSITIVE_INFINITY;}else{double a=low[axis]/d[axis],b=high[axis]/d[axis];near=Math.max(near,Math.min(a,b));far=Math.min(far,Math.max(a,b));}}
  return far>=near?near:Double.POSITIVE_INFINITY;
 }
 private void wall(Player p,State s){
  int tick=p.getTicksLived();if(s.direction==null||tick-s.lastWall<8||tick<=s.stepUntil||tick<=s.naturalStepUntil)return;
  var current=p.getBoundingBox();var probe=current.clone().expandDirectional(s.direction.clone().multiply(.16));World w=p.getWorld();
  for(int x=(int)Math.floor(probe.getMinX());x<=Math.floor(probe.getMaxX());x++)for(int z=(int)Math.floor(probe.getMinZ());z<=Math.floor(probe.getMaxZ());z++){
   if(!w.isChunkLoaded(x>>4,z>>4)||!Bukkit.isOwnedByCurrentRegion(new Location(w,x,p.getY(),z)))return;
   for(int y=(int)Math.floor(probe.getMinY()+.05);y<=Math.floor(probe.getMaxY()-.01);y++){
    var block=w.getBlockAt(x,y,z);if(block.isPassable())continue;var box=block.getBoundingBox();if(!box.overlaps(probe))continue;
    Vector normal;
    if(current.getMaxX()<=box.getMinX()+.001)normal=new Vector(-1,0,0);
    else if(current.getMinX()>=box.getMaxX()-.001)normal=new Vector(1,0,0);
    else if(current.getMaxZ()<=box.getMinZ()+.001)normal=new Vector(0,0,-1);
    else if(current.getMinZ()>=box.getMaxZ()-.001)normal=new Vector(0,0,1);
    else continue;
    if(s.direction.dot(normal)>=0)continue;
    s.wallNormal=normal;s.wallUntil=tick+2;s.lastWall=tick;s.speed*=.95;
    Vector rebound=s.direction.clone().multiply(s.speed);double into=rebound.dot(normal);if(into<0)rebound.subtract(normal.clone().multiply(into));rebound.add(normal.clone().multiply(.08));rebound.setY(Momentum.jumpVertical(p.getY(),s.takeoffY,p.getVelocity().getY()));p.setVelocity(rebound);return;
   }
  }
 }
 private boolean clear(World w,org.bukkit.util.BoundingBox box){
  if(box.getMinY()<w.getMinHeight()||box.getMaxY()>=w.getMaxHeight())return false;
  for(int x=(int)Math.floor(box.getMinX());x<=Math.floor(box.getMaxX());x++)
   for(int z=(int)Math.floor(box.getMinZ());z<=Math.floor(box.getMaxZ());z++){
    if(!w.isChunkLoaded(x>>4,z>>4)||!Bukkit.isOwnedByCurrentRegion(new Location(w,x,box.getMinY(),z)))return false;
    for(int y=(int)Math.floor(box.getMinY());y<=Math.floor(box.getMaxY());y++){
     var b=w.getBlockAt(x,y,z);if(!b.isPassable())for(var local:b.getCollisionShape().getBoundingBoxes())if(local.clone().shift(x,y,z).overlaps(box))return false;
    }
   }
  return true;
 }

 private void display(State s,boolean fading){hud.update(s.player,!fading,s.speed,settings.cap);}
 private void refreshDisplay(Player p){State s=states.get(p.getUniqueId());if(s!=null)display(s,false);else{Fade fade=fades.get(p.getUniqueId());if(fade!=null)display(fade.state,true);else hud.hide(p);}}
 private void music(Player p,State s,Nbs.Song song){
  if(!hud.enabled(p,false))return;
  if(s.musicPosition>=song.length()){if(s.musicRepeatWait<0)s.musicRepeatWait=settings.repeatWait;if(s.musicRepeatWait>0){s.musicRepeatWait--;return;}s.musicPosition=0;s.musicIndex=0;s.musicRepeatWait=-1;}
  int count=0;while(s.musicIndex<song.notes().size()&&song.notes().get(s.musicIndex).tick()<=s.musicPosition){var n=song.notes().get(s.musicIndex++);if(++count>1024)break;var layer=song.layers().get(n.layer());float volume=(float)(number("music-volume",.7,0,2)*n.velocity()*layer.volume()/10000.0);var custom=n.instrument()>=song.vanilla()?song.custom().get(n.instrument()-song.vanilla()):null;String sound=custom==null?"minecraft:block.note_block."+SOUNDS[n.instrument()]:custom.sound();float pitch=(float)Math.max(.5,Math.min(2,Math.pow(2,(n.key()-45+(custom==null?0:custom.key()-45)+n.cents()/100.0)/12.0)));
   // Positional packet at this listener's ears is independent of entity-silent metadata.
   volume*=s.musicGain;if(volume>0){p.playSound(p.getEyeLocation(),sound,SoundCategory.RECORDS,volume,pitch);s.musicSounds.add(sound);}
  }s.musicPosition+=song.tempo()/20.0;
 }
 @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
 public void fallDamage(EntityDamageEvent event){
  if(event.getCause()!=EntityDamageEvent.DamageCause.FALL||!(event.getEntity() instanceof Player player))return;
  State state=states.get(player.getUniqueId());
  if(state!=null&&eligible(player,state)&&jumpHeld(player,state)){
   event.setCancelled(true);
   player.setFallDistance(0);
  }
 }
 @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void teleport(PlayerTeleportEvent e){reset(e.getPlayer(),false);}
 @EventHandler public void death(PlayerDeathEvent e){reset(e.getEntity(),false);}
 @EventHandler public void quit(PlayerQuitEvent e){reset(e.getPlayer(),false);hud.hide(e.getPlayer());inputs.remove(e.getPlayer().getUniqueId());disabled.remove(e.getPlayer().getUniqueId());claims.forget(e.getPlayer().getUniqueId());}
 @EventHandler public void join(PlayerJoinEvent e){recover(e.getPlayer());}
 public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){
  if(args.length==1&&args[0].equalsIgnoreCase("reload")){if(!sender.hasPermission("bhop.admin")){sender.sendMessage("No permission.");return true;}for(State s:states.values())s.player.getScheduler().run(this,t->reset(s.player,false),null);reloadConfig();loadSettings();claims.refresh();sender.sendMessage("BHop reloaded.");return true;}
  if(args.length>=1&&args[0].equalsIgnoreCase("show")){
   if(!(sender instanceof Player p)){sender.sendMessage("This display setting requires a player.");return true;}if(!p.hasPermission("bhop.use")){p.sendMessage("No permission.");return true;}
   if(args.length<2||args.length>3||!Set.of("velocity","vertical","music").contains(args[1].toLowerCase(Locale.ROOT))){p.sendMessage("/bhop show <velocity|vertical|music> [t|f|true|false]");return true;}
   boolean velocity=!args[1].equalsIgnoreCase("music"),enabled=!hud.enabled(p,velocity);
   if(args.length==3){String flag=args[2].toLowerCase(Locale.ROOT);if(!Set.of("t","f","true","false").contains(flag)){p.sendMessage("Use t/f or true/false.");return true;}enabled=flag.equals("t")||flag.equals("true");}
   hud.set(p,velocity,enabled);if(!velocity&&!enabled){State active=states.get(p.getUniqueId());if(active!=null){stopNotes(active);active.musicGain=0;}cancelFade(p,true);}refreshDisplay(p);p.sendMessage((velocity?"Velocity BossBar":"BHop music")+": "+(enabled?"ON":"OFF"));return true;
  }
  if(args.length>0){sender.sendMessage("/bhop | /bhop reload | /bhop show <velocity|vertical|music> [t|f]");return true;}if(!(sender instanceof Player p)){sender.sendMessage("Console: bhop reload");return true;}if(!p.hasPermission("bhop.use")){p.sendMessage("No permission.");return true;}
  if(disabled.remove(p.getUniqueId()))p.sendMessage("BHop ON — sprint to start; keep holding jump.");else{disabled.add(p.getUniqueId());reset(p);p.sendMessage("BHop OFF");}return true;
 }
 @EventHandler public void territoryPluginEnabled(org.bukkit.event.server.PluginEnableEvent e){if(Set.of("Residence","Towny").contains(e.getPlugin().getName()))claims.refresh();}
 @EventHandler public void territoryPluginDisabled(org.bukkit.event.server.PluginDisableEvent e){if(Set.of("Residence","Towny").contains(e.getPlugin().getName()))claims.refresh();}
 public List<String> onTabComplete(CommandSender sender,Command cmd,String label,String[] args){
  if(!sender.hasPermission("bhop.use"))return List.of();List<String> options=List.of();
  if(args.length==1)options=sender.hasPermission("bhop.admin")?List.of("show","reload"):List.of("show");
  else if(args.length==2&&args[0].equalsIgnoreCase("show"))options=List.of("velocity","vertical","music");
  else if(args.length==3&&args[0].equalsIgnoreCase("show"))options=List.of("t","f","true","false");
  String prefix=args.length==0?"":args[args.length-1].toLowerCase(Locale.ROOT);return options.stream().filter(x->x.startsWith(prefix)).toList();
 }
}
