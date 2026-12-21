package org.telegram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.CookiegramDns;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.utils.settings.SharedSettings;

/** Cookiegram settings: browser (Comss DNS). */
public class CookiegramBrowserActivity extends BaseFragment {

    private static final int ROW_DNS = 0;

    private RecyclerListView listView;
    private final String highlightKey;

    public CookiegramBrowserActivity() {
        this(null);
    }

    public CookiegramBrowserActivity(String highlightKey) {
        this.highlightKey = highlightKey;
    }

    // New setting: add a row and a case here (link: t.me/cookiesettings?browser/<name>)
    private int rowForKey(String key) {
        if ("browser/dns".equals(key)) {
            return ROW_DNS;
        }
        return -1;
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonDrawable(new BackDrawable(false));
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.CgBrowser));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        fragmentView = new FrameLayout(context);
        fragmentView.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        FrameLayout frameLayout = (FrameLayout) fragmentView;

        listView = new RecyclerListView(context);
        listView.setVerticalScrollBarEnabled(false);
        listView.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        listView.setAdapter(new ListAdapter(context));
        actionBar.setAdaptiveBackground(listView);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        listView.setOnItemClickListener((view, position) -> {
            if (position == ROW_DNS) {
                boolean value = SharedSettings.comssDns.toggle();
                ((TextCheckCell) view).setChecked(value);
                CookiegramDns.applyAsync();
            }
        });

        final int target = rowForKey(highlightKey);
        if (target >= 0) {
            AndroidUtilities.runOnUIThread(() -> flashRow(target), 400);
        }
        return fragmentView;
    }

    private void flashRow(int position) {
        if (listView == null) {
            return;
        }
        RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(position);
        if (holder == null) {
            return;
        }
        final View view = holder.itemView;
        final int base = Theme.getColor(Theme.key_windowBackgroundWhite);
        final int accent = ColorUtils.blendARGB(base, Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader), 0.25f);
        ValueAnimator animator = ValueAnimator.ofObject(new ArgbEvaluator(), base, accent, base, accent, base);
        animator.setDuration(1600);
        animator.addUpdateListener(a -> view.setBackgroundColor((int) a.getAnimatedValue()));
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                view.setBackgroundColor(base);
            }
        });
        animator.start();
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        private final Context context;

        ListAdapter(Context context) {
            this.context = context;
        }

        @Override
        public int getItemCount() {
            return 2;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return holder.getAdapterPosition() == ROW_DNS;
        }

        @Override
        public int getItemViewType(int position) {
            return position == ROW_DNS ? 0 : 1;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            if (viewType == 0) {
                view = new TextCheckCell(context);
                view.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            } else {
                view = new TextInfoPrivacyCell(context);
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            if (position == ROW_DNS) {
                ((TextCheckCell) holder.itemView).setTextAndCheck(LocaleController.getString(R.string.CgDns), SharedSettings.comssDns.get(), false);
            } else {
                ((TextInfoPrivacyCell) holder.itemView).setText(LocaleController.getString(R.string.CgDnsInfo));
            }
        }
    }
}
