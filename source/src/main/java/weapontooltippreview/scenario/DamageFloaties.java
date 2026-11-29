package weapontooltippreview.scenario;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import org.lwjgl.util.vector.Vector2f;
import weapontooltippreview.WeaponTooltipPreviewSettings;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * Listens for enemy damage events in a preview scene and spawns vanilla floating damage numbers via
 * {@code CombatEngineAPI.addFloatingDamageText(...)} with vertical separation between shield, armor, hull, and EMP
 * numbers so simultaneous hits stay readable.
 */
public final class DamageFloaties implements DamageTakenModifier, DamageListener {

    /** Matches vanilla Starsector's {@code UIColors.FLOATY_*_DAMAGE_COLOR} values, plus electric cyan for EMP. */
    private static final Color SHIELD_COLOR = new Color(200, 200, 255);
    private static final Color ARMOR_COLOR = new Color(255, 255, 0);
    private static final Color HULL_COLOR = new Color(255, 50, 0);
    private static final Color EMP_COLOR = new Color(90, 225, 255);

    /** Vertical spawn offsets in UI units so simultaneous armor, hull & EMP numbers sit cleanly separated. */
    private static final float SHIELD_OFFSET_UI = 10f;
    private static final float ARMOR_OFFSET_UI = 13f;
    private static final float HULL_OFFSET_UI = -4f;
    private static final float EMP_WITH_DAMAGE_OFFSET_UI = -21f;
    private static final float EMP_SOLO_OFFSET_UI = 10f;
    private static final float MISSILE_OFFSET_UI = 8f;

    private static final class PendingHit {
        final CombatEntityAPI target;
        final float x;
        final float y;
        final boolean alreadyHulk;

        PendingHit(CombatEntityAPI target, float x, float y, boolean alreadyHulk) {
            this.target = target;
            this.x = x;
            this.y = y;
            this.alreadyHulk = alreadyHulk;
        }
    }

    private final CombatEngineAPI engine;
    private final List<PendingHit> pendingHits = new ArrayList<>();
    private float unitsPerUi = 2f;

    DamageFloaties(CombatEngineAPI engine) {
        this.engine = engine;
    }

    void setUnitsPerUi(float unitsPerUi) {
        if (unitsPerUi > 0f) this.unitsPerUi = unitsPerUi;
    }

    void clearPendingHits() {
        pendingHits.clear();
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point,
                                    boolean shieldHit) {
        if (!WeaponTooltipPreviewSettings.damageFloaties() || !isTrackedEnemy(target)) return null;
        boolean alreadyHulk = target instanceof ShipAPI && ((ShipAPI) target).isHulk();
        float x = point != null ? point.x : target.getLocation().x;
        float y = point != null ? point.y : target.getLocation().y;
        pendingHits.add(new PendingHit(target, x, y, alreadyHulk));
        return null;
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        PendingHit hit = popPendingHit(target);
        if (!WeaponTooltipPreviewSettings.damageFloaties() || result == null || !isTrackedEnemy(target)) return;
        if (hit != null && hit.alreadyHulk) return;
        if (hit == null && target instanceof ShipAPI && ((ShipAPI) target).isHulk()) return;

        float x = hit != null ? hit.x : target.getLocation().x;
        float y = hit != null ? hit.y : target.getLocation().y;
        boolean isShip = target instanceof ShipAPI;

        float shieldDamage = result.getDamageToShields();
        float armorDamage = result.getTotalDamageToArmor();
        float hullDamage = result.getDamageToHull();
        float empDamage = result.getEmpDamage();

        if (shieldDamage > 0f) {
            Vector2f loc = new Vector2f(x, y + SHIELD_OFFSET_UI * unitsPerUi);
            engine.addFloatingDamageText(loc, shieldDamage, SHIELD_COLOR, target, null);
        }
        if (armorDamage > 0f) {
            Vector2f loc = new Vector2f(x, y + ARMOR_OFFSET_UI * unitsPerUi);
            engine.addFloatingDamageText(loc, armorDamage, ARMOR_COLOR, target, null);
        }
        if (hullDamage > 0f) {
            float hullOffsetUi = isShip ? HULL_OFFSET_UI : MISSILE_OFFSET_UI;
            Vector2f loc = new Vector2f(x, y + hullOffsetUi * unitsPerUi);
            engine.addFloatingDamageText(loc, hullDamage, HULL_COLOR, target, null);
        }
        if (empDamage > 0f) {
            float empOffsetUi = (armorDamage > 0f || hullDamage > 0f) ? EMP_WITH_DAMAGE_OFFSET_UI : EMP_SOLO_OFFSET_UI;
            Vector2f loc = new Vector2f(x, y + empOffsetUi * unitsPerUi);
            engine.addFloatingDamageText(loc, empDamage, EMP_COLOR, target, null);
        }
    }

    private PendingHit popPendingHit(CombatEntityAPI target) {
        for (int i = pendingHits.size() - 1; i >= 0; i--) {
            if (pendingHits.get(i).target == target) {
                return pendingHits.remove(i);
            }
        }
        return null;
    }

    /** Any enemy ship, fighter, or missile in the preview scene. */
    private static boolean isTrackedEnemy(CombatEntityAPI target) {
        return target != null && target.getOwner() == Scenario.ENEMY_OWNER;
    }
}
