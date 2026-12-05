package io.github.shreeyansb.extension.solidexplorer;

import android.content.Context;
import android.content.res.Resources;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

import androidx.coordinatorlayout.widget.CoordinatorLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Moves the toolbar and the path bar (breadcrumb) of the file panels to the bottom of the screen.
 * <p>
 * The views of a panel are children of a CoordinatorLayout. The bars are moved by changing
 * their gravity when they are added. The app then hides the path bar by sliding it down
 * when scrolling, as it decides the direction from the gravity. Other views at the bottom,
 * such as the floating action button, are moved above the bars.
 */
@SuppressWarnings("unused")
public final class BottomBarsPatch {
    private static final String TAG = "MorpheSolidExplorer";

    /**
     * Preference key of the setting.
     */
    public static final String PREF_BOTTOM_BARS = "morphe_bottom_bars";

    /**
     * A setting of the app that recreates the main screen when changed, without other effects.
     */
    private static final String APP_PREF_RECREATING_SCREEN = "force_single_column";

    private static final int DEFAULT_TOOLBAR_HEIGHT_DP = 56;
    private static final int DEFAULT_PATH_BAR_HEIGHT_DP = 48;

    /**
     * Bottom margins added to views, to not add them twice when a view is added again.
     */
    private static final Map<View, Integer> addedBottomMargins = new WeakHashMap<>();

    private static final Map<String, Integer> ids = new HashMap<>();

    private static int toolbarHeight;
    private static int pathBarHeight;

    private static boolean isEnabled() {
        return Settings.getBoolean(PREF_BOTTOM_BARS, false);
    }

    /**
     * Injection point, at the start of the method called when a view is added to a panel.
     */
    public static void onPanelChildAdded(ViewGroup panel, View child) {
        try {
            if (child == null || !isEnabled()) {
                return;
            }
            if (!(child.getLayoutParams() instanceof CoordinatorLayout.LayoutParams)) {
                return;
            }
            CoordinatorLayout.LayoutParams params = (CoordinatorLayout.LayoutParams) child.getLayoutParams();

            int id = child.getId();
            if (id == View.NO_ID) {
                return;
            }

            Context context = child.getContext();
            if (id == getId(context, id, "smart_header")) {
                if (child instanceof ViewGroup) {
                    movePathBar((ViewGroup) child, params);
                }
            } else if (id == getId(context, id, "action_bar_panel")) {
                moveToolbar(child, params);
            } else if (id == getId(context, id, "list_container")
                    || id == getId(context, id, "empty_view")) {
                moveTopSpaceToBottom(child, params);
            } else if (isAtBottom(params.gravity)
                    && (params.dodgeInsetEdges & Gravity.BOTTOM) == Gravity.BOTTOM
                    && params.insetEdge == Gravity.NO_GRAVITY) {
                // Floating action button, filter field, search prompt and similar views.
                moveAboveBars(child, params);
            }
        } catch (Throwable ex) {
            Log.e(TAG, "Could not move the bars to the bottom", ex);
        }
    }

    /**
     * Injection point, at the start of the constructor of the class that hides views when
     * scrolling. Views moved above the bars are hidden by sliding them down further.
     *
     * @param distance The distance the view is moved down to hide it.
     */
    public static int adjustOverlayDistance(View view, int distance) {
        if (view == null) {
            return distance;
        }
        Integer added = addedBottomMargins.get(view);
        return added == null ? distance : distance + added;
    }

    /**
     * Injection point, at the start of the preference listener of the main screen.
     * The screen is recreated when the setting changes, so the new layout is used.
     */
    public static String remapPreferenceKey(String key) {
        return PREF_BOTTOM_BARS.equals(key) ? APP_PREF_RECREATING_SCREEN : key;
    }

    private static void moveToolbar(View toolbar, CoordinatorLayout.LayoutParams params) {
        params.gravity = withBottomGravity(params.gravity);
        // Above the navigation bar.
        params.dodgeInsetEdges |= Gravity.BOTTOM;
        if (params.height > 0) {
            toolbarHeight = params.height;
        }
    }

    private static void movePathBar(ViewGroup header, CoordinatorLayout.LayoutParams params) {
        Context context = header.getContext();
        int breadcrumbId = getId(context, header.getId(), "breadcrumb");
        View breadcrumb = breadcrumbId == 0 ? null : header.findViewById(breadcrumbId);

        int spaceForToolbar = 0;
        if (breadcrumb != null && breadcrumb.getParent() == header
                && breadcrumb.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams breadcrumbParams =
                    (ViewGroup.MarginLayoutParams) breadcrumb.getLayoutParams();

            // The path bar has a top margin to be below the toolbar.
            spaceForToolbar = breadcrumbParams.topMargin;
            breadcrumbParams.topMargin = 0;
            breadcrumb.setLayoutParams(breadcrumbParams);
            if (breadcrumbParams.height > 0) {
                pathBarHeight = breadcrumbParams.height;
            }

            // Move the shadow below the path bar above it, and flip it so it casts upwards.
            int breadcrumbIndex = header.indexOfChild(breadcrumb);
            List<View> after = new ArrayList<>();
            for (int i = breadcrumbIndex + 1; i < header.getChildCount(); i++) {
                after.add(header.getChildAt(i));
            }
            for (View view : after) {
                header.removeView(view);
                header.addView(view, header.indexOfChild(breadcrumb));
                view.setScaleY(-view.getScaleY());
            }
        }

        if (spaceForToolbar <= 0) {
            spaceForToolbar = toolbarHeight > 0 ? toolbarHeight : dpToPx(context, DEFAULT_TOOLBAR_HEIGHT_DP);
        }
        toolbarHeight = spaceForToolbar;

        params.gravity = withBottomGravity(params.gravity);
        params.topMargin = 0;
        params.bottomMargin = spaceForToolbar;
        params.dodgeInsetEdges |= Gravity.BOTTOM;
    }

    private static void moveTopSpaceToBottom(View view, CoordinatorLayout.LayoutParams params) {
        if (params.topMargin > 0) {
            params.bottomMargin = params.topMargin;
            params.topMargin = 0;
        }
        if (view.getPaddingTop() > 0) {
            view.setPadding(view.getPaddingLeft(), 0, view.getPaddingRight(), view.getPaddingTop());
        }
    }

    private static void moveAboveBars(View view, CoordinatorLayout.LayoutParams params) {
        Context context = view.getContext();
        int toolbar = toolbarHeight > 0 ? toolbarHeight : dpToPx(context, DEFAULT_TOOLBAR_HEIGHT_DP);
        int pathBar = pathBarHeight > 0 ? pathBarHeight : dpToPx(context, DEFAULT_PATH_BAR_HEIGHT_DP);
        int margin = toolbar + pathBar;

        Integer previous = addedBottomMargins.get(view);
        if (previous != null) {
            params.bottomMargin -= previous;
        }
        params.bottomMargin += margin;
        addedBottomMargins.put(view, margin);
    }

    private static boolean isAtBottom(int gravity) {
        return gravity != Gravity.NO_GRAVITY && (gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM;
    }

    private static int withBottomGravity(int gravity) {
        if (gravity == Gravity.NO_GRAVITY) {
            return Gravity.BOTTOM;
        }
        return (gravity & ~Gravity.VERTICAL_GRAVITY_MASK) | Gravity.BOTTOM;
    }

    /**
     * @param appId An id of the app, to find the resource package of the app. It is not the
     *              package name if the app was patched with a different package name.
     */
    private static int getId(Context context, int appId, String name) {
        Integer cached = ids.get(name);
        if (cached != null) {
            return cached;
        }

        Resources resources = context.getResources();
        String resourcePackage;
        try {
            resourcePackage = resources.getResourcePackageName(appId);
        } catch (Resources.NotFoundException ex) {
            return 0;
        }
        if ("android".equals(resourcePackage)) {
            // Not a view of the app.
            return 0;
        }

        int id = resources.getIdentifier(name, "id", resourcePackage);
        ids.put(name, id);
        return id;
    }

    private static int dpToPx(Context context, int dp) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp,
                context.getResources().getDisplayMetrics());
    }
}
