package com.github.darksoulq.ner.model;

import org.bukkit.event.inventory.ClickType;

public enum ControlAction {
    VIEW_RECIPE(ClickType.LEFT, Context.GLOBAL),
    VIEW_USES(ClickType.RIGHT, Context.GLOBAL),
    VIEW_TREE(ClickType.SHIFT_RIGHT, Context.GLOBAL),
    TOGGLE_BOOKMARK(ClickType.SHIFT_LEFT, Context.MAIN_MENU),
    CYCLE_TREE_RECIPE(ClickType.SHIFT_LEFT, Context.TREE),
    PRUNE_TREE_BRANCH(ClickType.DROP, Context.TREE);

    public enum Context {
        GLOBAL("Global"),
        MAIN_MENU("Main Menu"),
        TREE("Recipe Tree");

        public final String displayName;

        Context(String displayName) {
            this.displayName = displayName;
        }

        public boolean conflictsWith(Context other) {
            return this == other || this == GLOBAL || other == GLOBAL;
        }
    }

    public final ClickType defaultBind;
    public final Context context;

    ControlAction(ClickType defaultBind, Context context) {
        this.defaultBind = defaultBind;
        this.context = context;
    }
}