package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.utils.settings.SharedSettings;

/** Choose the launcher icon: Cookiegram / Cookie / Plane. */
public class CookiegramIconsActivity extends BaseFragment {

    private static LauncherIconController.LauncherIcon[] icons() {
        if (SharedSettings.megatronUnlocked.get()) {
            return new LauncherIconController.LauncherIcon[]{
                    LauncherIconController.LauncherIcon.DEFAULT,
                    LauncherIconController.LauncherIcon.COOKIE,
                    LauncherIconController.LauncherIcon.PLANE,
                    LauncherIconController.LauncherIcon.MEGATRON
            };
        }
        return new LauncherIconController.LauncherIcon[]{
                LauncherIconController.LauncherIcon.DEFAULT,
                LauncherIconController.LauncherIcon.COOKIE,
                LauncherIconController.LauncherIcon.PLANE
        };
    }

    private RecyclerListView listView;
    private ListAdapter adapter;

    public static String currentIconTitle() {
        for (LauncherIconController.LauncherIcon icon : icons()) {
            if (LauncherIconController.isEnabled(icon)) {
                return titleOf(icon);
            }
        }
        return titleOf(LauncherIconController.LauncherIcon.DEFAULT);
    }

    private static String titleOf(LauncherIconController.LauncherIcon icon) {
        switch (icon) {
            case COOKIE:
                return LocaleController.getString(R.string.CgIconCookie);
            case PLANE:
                return LocaleController.getString(R.string.CgIconPlane);
            case MEGATRON:
                return LocaleController.getString(R.string.CgIconMegatron);
            default:
                return LocaleController.getString(R.string.CgIconDefault);
        }
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonDrawable(new BackDrawable(false));
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.CgIconTitle));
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
        listView.setAdapter(adapter = new ListAdapter(context));
        actionBar.setAdaptiveBackground(listView);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        listView.setOnItemClickListener((view, position) -> {
            if (position < icons().length) {
                LauncherIconController.setIcon(icons()[position]);
                adapter.notifyItemRangeChanged(0, icons().length);
            }
        });
        return fragmentView;
    }

    private static class IconCell extends FrameLayout {
        private final FrameLayout preview;
        private final ImageView background;
        private final ImageView foreground;
        private final TextView textView;
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tick = new Path();
        private boolean checked;
        private boolean needDivider;

        IconCell(Context context) {
            super(context);
            setWillNotDraw(false);
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

            preview = new FrameLayout(context);
            preview.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setOval(0, 0, view.getWidth(), view.getHeight());
                }
            });
            preview.setClipToOutline(true);
            background = new ImageView(context);
            background.setScaleType(ImageView.ScaleType.FIT_XY);
            preview.addView(background, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            foreground = new ImageView(context);
            foreground.setScaleType(ImageView.ScaleType.FIT_XY);
            preview.addView(foreground, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            addView(preview, LayoutHelper.createFrame(52, 52, Gravity.LEFT | Gravity.CENTER_VERTICAL, 20, 0, 0, 0));

            textView = new TextView(context);
            textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            textView.setSingleLine(true);
            textView.setEllipsize(TextUtils.TruncateAt.END);
            textView.setGravity(Gravity.CENTER_VERTICAL);
            addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL, 86, 0, 64, 0));

            ringPaint.setStyle(Paint.Style.STROKE);
            tickPaint.setStyle(Paint.Style.STROKE);
            tickPaint.setStrokeCap(Paint.Cap.ROUND);
            tickPaint.setStrokeJoin(Paint.Join.ROUND);
        }

        void set(LauncherIconController.LauncherIcon icon, boolean isChecked, boolean divider) {
            background.setImageResource(icon.background);
            foreground.setImageResource(icon.foreground);
            textView.setText(titleOf(icon));
            checked = isChecked;
            needDivider = divider;
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(72) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float cx = getMeasuredWidth() - AndroidUtilities.dp(34);
            final float cy = AndroidUtilities.dp(36);
            final float r = AndroidUtilities.dp(12);
            if (checked) {
                ringPaint.setStyle(Paint.Style.FILL);
                ringPaint.setColor(Theme.getColor(Theme.key_featuredStickers_addButton));
                canvas.drawCircle(cx, cy, r, ringPaint);
                tickPaint.setColor(Theme.getColor(Theme.key_featuredStickers_buttonText));
                tickPaint.setStrokeWidth(AndroidUtilities.dp(2));
                tick.rewind();
                tick.moveTo(cx - r * 0.42f, cy + r * 0.02f);
                tick.lineTo(cx - r * 0.1f, cy + r * 0.34f);
                tick.lineTo(cx + r * 0.46f, cy - r * 0.3f);
                canvas.drawPath(tick, tickPaint);
            } else {
                ringPaint.setStyle(Paint.Style.STROKE);
                ringPaint.setStrokeWidth(AndroidUtilities.dp(2));
                ringPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon));
                canvas.drawCircle(cx, cy, r - AndroidUtilities.dp(1), ringPaint);
            }
            if (needDivider) {
                canvas.drawLine(AndroidUtilities.dp(86), getMeasuredHeight() - 1, getMeasuredWidth(), getMeasuredHeight() - 1, Theme.dividerPaint);
            }
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        private final Context context;

        ListAdapter(Context context) {
            this.context = context;
        }

        @Override
        public int getItemCount() {
            return icons().length + 1;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return holder.getAdapterPosition() < icons().length;
        }

        @Override
        public int getItemViewType(int position) {
            return position < icons().length ? 0 : 1;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view = viewType == 0 ? new IconCell(context) : new TextInfoPrivacyCell(context);
            view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            if (holder.getItemViewType() == 0) {
                LauncherIconController.LauncherIcon icon = icons()[position];
                ((IconCell) holder.itemView).set(icon, LauncherIconController.isEnabled(icon), position < icons().length - 1);
            } else {
                ((TextInfoPrivacyCell) holder.itemView).setText(LocaleController.getString(R.string.CgIconHint));
            }
        }
    }
}
