package org.telegram.ui;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.CookiegramVersion;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.utils.settings.SharedSettings;

import java.util.Locale;

/**
 * Cookiegram settings hub: app header (icon, name, version), categories and links.
 */
public class CookiegramSettingsActivity extends BaseFragment {

    private static final String CHANNEL_URL = "https://t.me/cookiegramofficial";
    private static final String CHANNEL_HANDLE = "@cookiegramofficial";
    private static final String CHAT_URL = "https://t.me/+0Y31EvtwEm9lZGJi";

    private static final int VIEW_PROFILE = 0, VIEW_HEADER = 1, VIEW_TEXT = 2, VIEW_SHADOW = 3;

    private RecyclerListView listView;

    private int rowCount;
    private int profileRow;
    private int profileShadowRow;
    private int categoriesHeaderRow;
    private int appearanceRow;
    private int chatsRow;
    private int browserRow;
    private int categoriesShadowRow;
    private int linksHeaderRow;
    private int channelRow;
    private int chatRow;
    private int linksShadowRow;

    // deep link (t.me/cookiesettings?design/...) that belongs to a sub page: opened once the hub is on screen
    private String pendingKey;
    private boolean pendingChats;
    private boolean pendingBrowser;

    public CookiegramSettingsActivity() {
        this(null);
    }

    public CookiegramSettingsActivity(String highlightKey) {
        if (highlightKey != null) {
            String key = highlightKey.toLowerCase(Locale.ROOT);
            if (key.startsWith("design") || key.startsWith("menu") || key.startsWith("md3") || key.equals("appearance")) {
                pendingKey = key;
                pendingChats = false;
            } else if (key.startsWith("chats")) {
                pendingKey = key;
                pendingChats = true;
            } else if (key.startsWith("browser")) {
                pendingKey = key;
                pendingBrowser = true;
            }
        }
    }

    @Override
    public boolean onFragmentCreate() {
        rowCount = 0;
        profileRow = rowCount++;
        profileShadowRow = rowCount++;
        categoriesHeaderRow = rowCount++;
        appearanceRow = rowCount++;
        chatsRow = rowCount++;
        browserRow = rowCount++;
        categoriesShadowRow = rowCount++;
        linksHeaderRow = rowCount++;
        channelRow = rowCount++;
        chatRow = rowCount++;
        linksShadowRow = rowCount++;
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonDrawable(new BackDrawable(false));
        actionBar.setAllowOverlayTitle(false);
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
            if (position == appearanceRow) {
                presentFragment(new CookiegramAppearanceActivity());
            } else if (position == chatsRow) {
                presentFragment(new CookiegramChatsActivity());
            } else if (position == browserRow) {
                presentFragment(new CookiegramBrowserActivity());
            } else if (position == channelRow) {
                Browser.openUrl(context, CHANNEL_URL);
            } else if (position == chatRow) {
                Browser.openUrl(context, CHAT_URL);
            }
        });
        return fragmentView;
    }

    @Override
    public void onTransitionAnimationEnd(boolean isOpen, boolean backward) {
        super.onTransitionAnimationEnd(isOpen, backward);
        if (isOpen && !backward && pendingKey != null) {
            String key = pendingKey;
            pendingKey = null;
            if (pendingBrowser) {
                presentFragment(new CookiegramBrowserActivity(key));
            } else if (pendingChats) {
                presentFragment(new CookiegramChatsActivity(key));
            } else {
                presentFragment(new CookiegramAppearanceActivity(key.equals("appearance") ? null : key));
            }
        }
    }

    private int versionTaps;
    private long lastVersionTap;

    // easter egg: 7 quick taps on the version unlock the "Megatron" icon
    private void onVersionTap() {
        final long now = System.currentTimeMillis();
        versionTaps = (now - lastVersionTap > 1500) ? 1 : versionTaps + 1;
        lastVersionTap = now;
        if (SharedSettings.megatronUnlocked.get()) {
            if (versionTaps == 3) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, LocaleController.getString(R.string.CgMegatronAlready)).show();
            }
            return;
        }
        final int left = 7 - versionTaps;
        if (left <= 0) {
            SharedSettings.megatronUnlocked.set(true);
            versionTaps = 0;
            BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, LocaleController.getString(R.string.CgMegatronUnlocked)).show();
        } else if (versionTaps >= 4) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, LocaleController.formatString("CgMegatronLeft", R.string.CgMegatronLeft, left)).show();
        }
    }

    private static String getVersionText(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            return info.versionName + " (" + code + ")";
        } catch (Throwable ignore) {
            return BuildVars.BUILD_VERSION_STRING;
        }
    }

    private static class ProfileView extends LinearLayout {

        ProfileView(Context context, Runnable onVersionClick) {
            super(context);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setPadding(0, AndroidUtilities.dp(16), 0, AndroidUtilities.dp(20));
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

            ImageView icon = new ImageView(context);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Drawable appIcon = context.getPackageManager().getApplicationIcon(context.getApplicationInfo());
            icon.setImageDrawable(appIcon);
            icon.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), AndroidUtilities.dp(22));
                }
            });
            icon.setClipToOutline(true);
            addView(icon, LayoutHelper.createLinear(88, 88, Gravity.CENTER_HORIZONTAL));

            TextView name = new TextView(context);
            name.setText(LocaleController.getString(R.string.AppName));
            name.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            name.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
            name.setTypeface(AndroidUtilities.bold());
            name.setGravity(Gravity.CENTER);
            addView(name, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 12, 0, 0));

            TextView version = new TextView(context);
            version.setText(CookiegramVersion.full());
            version.setOnClickListener(v -> onVersionClick.run());
            version.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2));
            version.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            version.setGravity(Gravity.CENTER);
            addView(version, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 2, 0, 0));
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {

        private final Context context;

        ListAdapter(Context context) {
            this.context = context;
        }

        @Override
        public int getItemCount() {
            return rowCount;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int position = holder.getAdapterPosition();
            return position == appearanceRow || position == chatsRow || position == browserRow || position == channelRow || position == chatRow;
        }

        @Override
        public int getItemViewType(int position) {
            if (position == profileRow) {
                return VIEW_PROFILE;
            } else if (position == categoriesHeaderRow || position == linksHeaderRow) {
                return VIEW_HEADER;
            } else if (position == profileShadowRow || position == categoriesShadowRow || position == linksShadowRow) {
                return VIEW_SHADOW;
            }
            return VIEW_TEXT;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case VIEW_PROFILE:
                    view = new ProfileView(context, CookiegramSettingsActivity.this::onVersionTap);
                    break;
                case VIEW_HEADER:
                    view = new HeaderCell(context);
                    view.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
                    break;
                case VIEW_SHADOW:
                    view = new ShadowSectionCell(context);
                    break;
                default:
                    view = new TextCell(context);
                    view.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
                    break;
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case VIEW_HEADER:
                    ((HeaderCell) holder.itemView).setText(LocaleController.getString(position == categoriesHeaderRow ? R.string.CgCategories : R.string.CgLinks));
                    break;
                case VIEW_TEXT: {
                    TextCell cell = (TextCell) holder.itemView;
                    if (position == appearanceRow) {
                        cell.setTextAndIcon(LocaleController.getString(R.string.CgAppearance), R.drawable.msg_theme, true);
                    } else if (position == chatsRow) {
                        cell.setTextAndIcon(LocaleController.getString(R.string.CgChats), R.drawable.msg_msgbubble, true);
                    } else if (position == browserRow) {
                        cell.setTextAndIcon(LocaleController.getString(R.string.CgBrowser), R.drawable.msg_language, false);
                    } else if (position == channelRow) {
                        cell.setTextAndValueAndIcon(LocaleController.getString(R.string.CgLinkChannel), CHANNEL_HANDLE, R.drawable.msg_channel, true);
                    } else if (position == chatRow) {
                        cell.setTextAndValueAndIcon(LocaleController.getString(R.string.CgLinkChat), LocaleController.getString(R.string.CgLinkJoin), R.drawable.msg_groups, false);
                    }
                    break;
                }
                default:
                    break;
            }
        }
    }
}
