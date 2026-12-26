/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.render;

import java.awt.Color;

/** Small UI-neutral surface rendered by RenderModePanel; production wraps a Starsector InteractionDialogAPI. */
public interface ModeDialogSurface {
    void clearText();

    void setLargeFont();

    void setOrbitronFont();

    void setVictorFont();

    void addPara(String text, Color color);

    void highlight(Color color, String... tokens);

    void addOption(String text, Object id, Color color);

    void setEscapeOption(String text, Object id);
}
