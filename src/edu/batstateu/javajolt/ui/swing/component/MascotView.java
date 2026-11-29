package edu.batstateu.javajolt.ui.swing.component;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;

/** The team's Aseprite mascot, shared across all JavaJolt screens. */
public final class MascotView extends CharacterPortraitView implements Accessible {
    public MascotView() {
        super(true); // Preserve the gentle idle floating animation.
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) accessibleContext = new AccessibleJComponent() {};
        return accessibleContext;
    }

    @Override
    protected String spritePath(CharacterEmotion emotion) {
        return CharacterSpriteCatalog.mascot(emotion);
    }
}
