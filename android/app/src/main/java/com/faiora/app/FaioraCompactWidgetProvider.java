// (2026-07-13) 2x1 / 3x1 Minimal Compact Task Pill widget provider. Prev: none
package com.faiora.app;

public class FaioraCompactWidgetProvider extends FaioraQuickAddWidgetProvider {
    @Override
    protected boolean allowExpandedChips() {
        return false;
    }

    @Override
    protected boolean preferMinimalMode() {
        return true;
    }
}
