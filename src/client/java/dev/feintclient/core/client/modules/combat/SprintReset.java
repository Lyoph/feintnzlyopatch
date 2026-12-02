package dev.feintclient.core.client.modules.combat;

import java.util.LinkedHashMap;
import java.util.Map;
import dev.feintclient.core.client.event.AttackStartEvent;
import dev.feintclient.core.client.event.AttackEvents;
import dev.feintclient.core.client.event.MovementInputEvents;
import dev.feintclient.core.client.modules.SchemaModule;
import dev.feintclient.core.client.modules.combat.combo.ComboHelper;
import dev.feintclient.core.client.modules.combat.combo.ComboMode;
import dev.feintclient.core.client.modules.combat.combo.STap;
import dev.feintclient.core.client.modules.combat.combo.WTap;
import dev.feintclient.core.client.modules.movement.MoveFix;

public class SprintReset extends SchemaModule {
   private static final String W_TAP = "W-Tap";
   private static final String S_TAP = "S-Tap";
   private final Map<String, ComboMode> modes = new LinkedHashMap<>();

   public SprintReset() {
      super("Sprint Reset", "Combat");
      ComboHelper.instance = this;
      this.modes.put("W-Tap", new WTap());
      this.modes.put("S-Tap", new STap());
      AttackEvents.register(this::onAttack);
      MovementInputEvents.register(this::onMovement);
   }

   @Override
   public void onEnable() {
      this.modes.values().forEach(ComboMode::onEnable);
   }

   @Override
   public void onDisable() {
      this.modes.values().forEach(ComboMode::onDisable);
   }

   private void onAttack(AttackStartEvent e) {
      if (this.isEnabled()) {
         ComboMode mode = this.getCurrentMode();
         if (mode != null) {
            mode.onAttack(e);
         }
      }
   }

   private void onMovement(MoveFix.EventMovementInput e) {
      if (this.isEnabled()) {
         ComboMode mode = this.getCurrentMode();
         if (mode != null) {
            mode.onMovement(e);
         }
      }
   }

   private ComboMode getCurrentMode() {
      String mode = this.getSetting("Mode", "W-Tap");
      return this.modes.get(mode);
   }

   @Override
   public <T> T getSetting(String key, T defaultValue) {
      return super.getSetting(key, defaultValue);
   }
}
