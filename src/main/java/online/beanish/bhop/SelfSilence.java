package online.beanish.bhop;
import org.bukkit.entity.Player;
import java.lang.reflect.*;
import java.util.List;
/** Send only the silent field to the local player immediately, including an explicit false on restoration. */
final class SelfSilence {
 private static final class Access {
  static final Object KEY;
  static final Method CREATE,SEND;
  static final Constructor<?> PACKET;
  static final Field CONNECTION;
  static {
   try {
    var field=Class.forName("net.minecraft.world.entity.Entity").getDeclaredField("DATA_SILENT");field.setAccessible(true);KEY=field.get(null);
    CREATE=Class.forName("net.minecraft.network.syncher.SynchedEntityData$DataValue").getMethod("create",Class.forName("net.minecraft.network.syncher.EntityDataAccessor"),Object.class);
    PACKET=Class.forName("net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket").getConstructor(int.class,List.class);
    CONNECTION=Class.forName("net.minecraft.server.level.ServerPlayer").getField("connection");
    SEND=CONNECTION.getType().getMethod("send",Class.forName("net.minecraft.network.protocol.Packet"));
   }catch(ReflectiveOperationException ex){throw new ExceptionInInitializerError(ex);}
  }
 }
 static void send(Player player,boolean silent)throws ReflectiveOperationException {
  Object handle=player.getClass().getMethod("getHandle").invoke(player);
  Object value=Access.CREATE.invoke(null,Access.KEY,silent);
  Access.SEND.invoke(Access.CONNECTION.get(handle),Access.PACKET.newInstance(player.getEntityId(),List.of(value)));
 }
}
