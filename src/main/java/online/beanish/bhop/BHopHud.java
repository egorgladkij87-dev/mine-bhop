package online.beanish.bhop;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
/** Per-player displays; every mutation runs on that player's entity thread. */
final class BHopHud {
 private final NamespacedKey velocityKey,musicKey;
 private final Map<UUID,Bars> players=new ConcurrentHashMap<>();
 private static final class Bars {BossBar velocity;}
 BHopHud(JavaPlugin plugin){velocityKey=new NamespacedKey(plugin,"show_velocity");musicKey=new NamespacedKey(plugin,"show_music");}
 boolean enabled(Player p,boolean velocity){Byte flag=p.getPersistentDataContainer().get(velocity?velocityKey:musicKey,PersistentDataType.BYTE);return flag==null?!velocity:flag!=0;}
 void set(Player p,boolean velocity,boolean enabled){p.getPersistentDataContainer().set(velocity?velocityKey:musicKey,PersistentDataType.BYTE,(byte)(enabled?1:0));}
 private static float ratio(double value,double maximum){return (float)(Double.isFinite(value)&&Double.isFinite(maximum)&&maximum>0?Math.max(0,Math.min(1,value/maximum)):0);}
 void update(Player p,boolean moving,double speed,double cap){
  if(!moving||!enabled(p,true)){hide(p);return;}
  Bars bars=players.computeIfAbsent(p.getUniqueId(),id->new Bars());
  if(bars.velocity==null){bars.velocity=BossBar.bossBar(Component.empty(),0,BossBar.Color.PURPLE,BossBar.Overlay.PROGRESS);p.showBossBar(bars.velocity);}
  bars.velocity.name(Component.text(String.format(Locale.ROOT,"BHop horizontal momentum: %.1f / %.1f blocks/s",speed*20,cap*20)));bars.velocity.progress(ratio(speed,cap));
 }

 void hide(Player p){Bars bars=players.remove(p.getUniqueId());if(bars!=null){if(bars.velocity!=null)p.hideBossBar(bars.velocity);}}
 int activePlayers(){return players.size();}
}
