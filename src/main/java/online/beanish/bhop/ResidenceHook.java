package online.beanish.bhop;
import com.bekvon.bukkit.residence.Residence;
import com.bekvon.bukkit.residence.protection.FlagPermissions;
/** Linked only after Residence is present; avoids scanning its optional WorldEdit method types. */
final class ResidenceHook {static ClaimRules.Rule create(){FlagPermissions.addFlag("bhop");Residence residence=Residence.getInstance();return location->{var claim=residence.getResidenceManager().getByLoc(location);return claim==null||claim.getPermissions().has("bhop",true);};}}
