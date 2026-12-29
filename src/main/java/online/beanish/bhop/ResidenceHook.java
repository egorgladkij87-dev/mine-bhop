package online.beanish.bhop;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/** Optional Residence bridge loaded reflectively so Residence is not a build dependency. */
final class ResidenceHook {
    private ResidenceHook() { }

    static ClaimRules.Rule create(Plugin residencePlugin) throws ReflectiveOperationException {
        ClassLoader loader = residencePlugin.getClass().getClassLoader();

        Class<?> flagPermissions = Class.forName(
                "com.bekvon.bukkit.residence.protection.FlagPermissions", true, loader);
        flagPermissions.getMethod("addFlag", String.class).invoke(null, "bhop");

        Class<?> residenceClass = Class.forName(
                "com.bekvon.bukkit.residence.Residence", true, loader);
        Object residence = residenceClass.getMethod("getInstance").invoke(null);
        Object manager = residenceClass.getMethod("getResidenceManager").invoke(residence);
        Method getByLocation = manager.getClass().getMethod("getByLoc", Location.class);

        return location -> {
            Object claim = getByLocation.invoke(manager, location);
            if (claim == null) {
                return true;
            }
            Object permissions = claim.getClass().getMethod("getPermissions").invoke(claim);
            Method hasFlag = permissions.getClass().getMethod("has", String.class, boolean.class);
            return Boolean.TRUE.equals(hasFlag.invoke(permissions, "bhop", true));
        };
    }
}
