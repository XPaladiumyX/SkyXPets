package net.skyxnetwork.skyxpets.menu;

public record MenuAction(MenuAction.Action action, String value) {
   public static MenuAction of(MenuAction.Action action) {
      return new MenuAction(action, "");
   }

   public enum Action {
      OPEN_PET,
      STORE,
      SUMMON,
      AWAY,
      FEED_ONE,
      FEED_STACK,
      FEED_ALL,
      CUSTOMIZE,
      SETTINGS,
      HIDE,
      SHOW,
      SOUNDS,
      PARTICLES,
      RENAME,
      COLORS,
      VARIANTS,
      ACCESSORIES,
      COLOR,
      VARIANT,
      ACCESSORY,
      BACK,
      PREVIOUS,
      NEXT;
   }
}
