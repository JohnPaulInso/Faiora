// (2026-07-13) 4x1 Google-style Faiora Quick Search Bar widget provider. Prev: none
package com.faiora.app;

public class FaioraBarWidgetProvider extends FaioraQuickAddWidgetProvider {
    @Override
    protected boolean allowExpandedChips() {
        return false;
    }

    @Override
    protected boolean preferMinimalMode() {
        return false;
    }
}
