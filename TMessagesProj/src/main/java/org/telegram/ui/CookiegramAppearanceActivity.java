package org.telegram.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.utils.settings.BooleanSetting;
import org.telegram.utils.settings.SharedSettings;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.Switch;

import java.util.Locale;

public class CookiegramAppearanceActivity extends BaseFragment {

    private static final int VIEW_HEADER = 0, VIEW_CHECK = 1, VIEW_INFO = 2, VIEW_TEXT = 3, VIEW_MD3_MASTER = 4, VIEW_MD3_ITEM = 5;
    private static final int MD3_ITEMS = 4;

    private RecyclerListView listView;
    private LinearLayoutManager layoutManager;
    private ListAdapter adapter;

    private int rowCount;
    private int designHeaderRow;
    private int toggleDesignRow;
    private int iconRow;
    private int designInfoRow;
    private int menuHeaderRow;
    private int menuOrderRow;
    private int menuInfoRow;
    private int md3HeaderRow;
    private int md3MasterRow;
    private int md3SliderRow;
    private int md3SwitchRow;
    private int md3PlayerRow;
    private int md3FabRow;
    private int md3InfoRow;

    private boolean md3Expanded = true;

    private final String highlightKey;

    public CookiegramAppearanceActivity() {
        this(null);
    }

    public CookiegramAppearanceActivity(String highlightKey) {
        this.highlightKey = highlightKey;
    }

    private void updateRows() {
        rowCount = 0;
        designHeaderRow = rowCount++;
        toggleDesignRow = rowCount++;
        iconRow = rowCount++;
        designInfoRow = rowCount++;
        menuHeaderRow = rowCount++;
        menuOrderRow = rowCount++;
        menuInfoRow = rowCount++;
        md3HeaderRow = rowCount++;
        md3MasterRow = rowCount++;
        if (md3Expanded) {
            md3SliderRow = rowCount++;
            md3SwitchRow = rowCount++;
            md3PlayerRow = rowCount++;
            md3FabRow = rowCount++;
        } else {
            md3SliderRow = md3SwitchRow = md3PlayerRow = md3FabRow = -1;
        }
        md3InfoRow = rowCount++;
    }

    @Override
    public boolean onFragmentCreate() {
        updateRows();
        return super.onFragmentCreate();
    }

    // New setting: add a row above and a case here.
    private int rowForKey(String key) {
        if (key == null) {
            return -1;
        }
        switch (key.toLowerCase(Locale.ROOT)) {
            case "design":
                return designHeaderRow;
            case "design/toggledesign":
                return toggleDesignRow;
            case "design/icon":
                return iconRow;
            case "menu":
                return menuHeaderRow;
            case "menu/order":
                return menuOrderRow;
            case "md3":
                return md3HeaderRow;
            case "md3/slider":
                return md3SliderRow;
            case "md3/switch":
                return md3SwitchRow;
            case "md3/player":
                return md3PlayerRow;
            case "md3/fab":
                return md3FabRow;
        }
        return -1;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (adapter != null && iconRow >= 0) {
            adapter.notifyItemChanged(iconRow);
        }
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonDrawable(new BackDrawable(false));
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.CgAppearance));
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
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        listView.setAdapter(adapter = new ListAdapter(context));
        actionBar.setAdaptiveBackground(listView);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        listView.setOnItemClickListener((view, position) -> {
            if (position == toggleDesignRow) {
                boolean value = SharedSettings.oldDesign.toggle();
                ((TextCheckCell) view).setChecked(value);
            } else if (position == menuOrderRow) {
                presentFragment(new CookiegramMenuOrderActivity());
            } else if (position == iconRow) {
                presentFragment(new CookiegramIconsActivity());
            } else if (position == md3MasterRow) {
                if (view instanceof Md3MasterCell && ((Md3MasterCell) view).lastDownInSwitchZone()) {
                    SharedSettings.md3Enabled.toggle();
                    adapter.notifyItemRangeChanged(md3MasterRow, 1 + (md3Expanded ? MD3_ITEMS : 0));
                } else {
                    toggleMd3Expanded();
                }
            } else if (position == md3SliderRow) {
                toggleMd3Part(SharedSettings.md3Slider, position);
            } else if (position == md3SwitchRow) {
                toggleMd3Part(SharedSettings.md3Switches, position);
            } else if (position == md3PlayerRow) {
                toggleMd3Part(SharedSettings.md3Player, position);
            } else if (position == md3FabRow) {
                toggleMd3Part(SharedSettings.md3Fab, position);
            }
        });

        final int target = rowForKey(highlightKey);
        if (target >= 0) {
            AndroidUtilities.runOnUIThread(() -> {
                if (listView == null) {
                    return;
                }
                layoutManager.scrollToPositionWithOffset(target, AndroidUtilities.dp(120));
                AndroidUtilities.runOnUIThread(() -> flashRow(target), 150);
            }, 300);
        }
        return fragmentView;
    }

    private void toggleMd3Part(BooleanSetting setting, int position) {
        setting.toggle();
        adapter.notifyItemChanged(position);
        adapter.notifyItemChanged(md3MasterRow);
    }

    private void toggleMd3Expanded() {
        md3Expanded = !md3Expanded;
        updateRows();
        if (md3Expanded) {
            adapter.notifyItemRangeInserted(md3MasterRow + 1, MD3_ITEMS);
        } else {
            adapter.notifyItemRangeRemoved(md3MasterRow + 1, MD3_ITEMS);
        }
        adapter.notifyItemChanged(md3MasterRow);
    }

    private static int md3EnabledCount() {
        int count = 0;
        if (SharedSettings.md3Slider.get()) {
            count++;
        }
        if (SharedSettings.md3Switches.get()) {
            count++;
        }
        if (SharedSettings.md3Player.get()) {
            count++;
        }
        if (SharedSettings.md3Fab.get()) {
            count++;
        }
        return count;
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

    // ------------------------------------------------------------------ cells

    /** "Material Design 3  3/3 v" on the left (expands the list) and the master switch on the right. */
    private static class Md3MasterCell extends FrameLayout {
        private final TextView titleView;
        private final TextView countView;
        private final ImageView arrowView;
        private final Switch switchView;
        private float downX;

        Md3MasterCell(Context context) {
            super(context);
            setWillNotDraw(false);
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

            titleView = new TextView(context);
            titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            titleView.setSingleLine(true);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            titleView.setGravity(Gravity.CENTER_VERTICAL);
            addView(titleView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, Gravity.LEFT | Gravity.CENTER_VERTICAL, 21, 0, 0, 0));

            countView = new TextView(context);
            countView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            countView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            countView.setTypeface(AndroidUtilities.bold());
            countView.setGravity(Gravity.CENTER_VERTICAL);
            addView(countView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, Gravity.LEFT | Gravity.CENTER_VERTICAL, 190, 0, 0, 0));

            arrowView = new ImageView(context);
            arrowView.setImageResource(R.drawable.arrow_more);
            arrowView.setColorFilter(new android.graphics.PorterDuffColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), android.graphics.PorterDuff.Mode.SRC_IN));
            addView(arrowView, LayoutHelper.createFrame(20, 20, Gravity.LEFT | Gravity.CENTER_VERTICAL, 230, 0, 0, 0));

            switchView = new Switch(context);
            switchView.setColors(Theme.key_switch2Track, Theme.key_switch2TrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
            addView(switchView, LayoutHelper.createFrame(37, 20, Gravity.RIGHT | Gravity.CENTER_VERTICAL, 22, 0, 22, 0));
        }

        void set(String title, int enabled, boolean expanded, boolean masterOn) {
            titleView.setText(title);
            countView.setText(enabled + "/" + MD3_ITEMS);
            arrowView.setRotation(expanded ? 180f : 0f);
            switchView.setChecked(masterOn, false);
        }

        boolean lastDownInSwitchZone() {
            return downX > getWidth() - AndroidUtilities.dp(86);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                downX = ev.getX();
            }
            return super.dispatchTouchEvent(ev);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(56) + 1, MeasureSpec.EXACTLY));
            // keep the count and the arrow right after the title, whatever its width
            final int titleEnd = AndroidUtilities.dp(21) + titleView.getMeasuredWidth();
            ((LayoutParams) countView.getLayoutParams()).leftMargin = titleEnd + AndroidUtilities.dp(10);
            ((LayoutParams) arrowView.getLayoutParams()).leftMargin = titleEnd + AndroidUtilities.dp(10) + countView.getMeasuredWidth() + AndroidUtilities.dp(4);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float x = getMeasuredWidth() - AndroidUtilities.dp(86);
            canvas.drawLine(x, AndroidUtilities.dp(14), x, getMeasuredHeight() - AndroidUtilities.dp(14), Theme.dividerPaint);
            canvas.drawLine(AndroidUtilities.dp(21), getMeasuredHeight() - 1, getMeasuredWidth(), getMeasuredHeight() - 1, Theme.dividerPaint);
        }
    }

    /** Round "check" indicator: filled accent circle with a tick when on, outlined when off. */
    private static class CheckMark extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tick = new Path();
        private boolean checked;

        CheckMark(Context context) {
            super(context);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
        }

        void setChecked(boolean value) {
            checked = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float w = getWidth();
            final float h = getHeight();
            final float r = Math.min(w, h) / 2f - AndroidUtilities.dp(1);
            if (checked) {
                fill.setColor(Theme.getColor(Theme.key_featuredStickers_addButton));
                canvas.drawCircle(w / 2f, h / 2f, r, fill);
                stroke.setColor(Theme.getColor(Theme.key_featuredStickers_buttonText));
                stroke.setStrokeWidth(AndroidUtilities.dp(2));
                tick.rewind();
                tick.moveTo(w * 0.29f, h * 0.52f);
                tick.lineTo(w * 0.44f, h * 0.67f);
                tick.lineTo(w * 0.72f, h * 0.35f);
                canvas.drawPath(tick, stroke);
            } else {
                stroke.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon));
                stroke.setStrokeWidth(AndroidUtilities.dp(2));
                canvas.drawCircle(w / 2f, h / 2f, r, stroke);
            }
        }
    }

    private static class Md3ItemCell extends FrameLayout {
        private final TextView textView;
        private final CheckMark checkMark;
        private boolean needDivider;

        Md3ItemCell(Context context) {
            super(context);
            setWillNotDraw(false);
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

            checkMark = new CheckMark(context);
            addView(checkMark, LayoutHelper.createFrame(26, 26, Gravity.LEFT | Gravity.CENTER_VERTICAL, 56, 0, 0, 0));

            textView = new TextView(context);
            textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            textView.setSingleLine(true);
            textView.setEllipsize(TextUtils.TruncateAt.END);
            textView.setGravity(Gravity.CENTER_VERTICAL);
            addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL, 100, 0, 16, 0));
        }

        void set(String text, boolean checked, boolean divider, boolean masterOn) {
            textView.setText(text);
            checkMark.setChecked(checked);
            needDivider = divider;
            final float alpha = masterOn ? 1f : 0.45f;
            textView.setAlpha(alpha);
            checkMark.setAlpha(alpha);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(52) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (needDivider) {
                canvas.drawLine(AndroidUtilities.dp(100), getMeasuredHeight() - 1, getMeasuredWidth(), getMeasuredHeight() - 1, Theme.dividerPaint);
            }
        }
    }

    // ---------------------------------------------------------------- adapter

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
            int type = holder.getItemViewType();
            if (type == VIEW_MD3_MASTER || type == VIEW_MD3_ITEM) {
                return true;
            }
            int position = holder.getAdapterPosition();
            return position == toggleDesignRow || position == menuOrderRow || position == iconRow;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case VIEW_HEADER:
                    view = new HeaderCell(context);
                    view.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
                    break;
                case VIEW_CHECK:
                    view = new TextCheckCell(context);
                    view.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
                    break;
                case VIEW_TEXT:
                    view = new TextCell(context);
                    view.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
                    break;
                case VIEW_MD3_MASTER:
                    view = new Md3MasterCell(context);
                    break;
                case VIEW_MD3_ITEM:
                    view = new Md3ItemCell(context);
                    break;
                default:
                    view = new TextInfoPrivacyCell(context);
                    break;
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case VIEW_HEADER:
                    String title;
                    if (position == menuHeaderRow) {
                        title = LocaleController.getString(R.string.CgMenuHeader);
                    } else if (position == md3HeaderRow) {
                        title = LocaleController.getString(R.string.CgMd3);
                    } else {
                        title = "Дизайн";
                    }
                    ((HeaderCell) holder.itemView).setText(title);
                    break;
                case VIEW_TEXT:
                    if (position == iconRow) {
                        ((TextCell) holder.itemView).setTextAndValueAndIcon(LocaleController.getString(R.string.CgIconTitle), CookiegramIconsActivity.currentIconTitle(), R.drawable.msg_customize, false);
                    } else {
                        ((TextCell) holder.itemView).setTextAndIcon(LocaleController.getString(R.string.CgMenuNavigation), R.drawable.msg_reorder, false);
                    }
                    break;
                case VIEW_CHECK:
                    ((TextCheckCell) holder.itemView).setTextAndCheck("Старый дизайн", SharedSettings.oldDesign.get(), false);
                    break;
                case VIEW_MD3_MASTER:
                    ((Md3MasterCell) holder.itemView).set(LocaleController.getString(R.string.CgMd3), md3EnabledCount(), md3Expanded, SharedSettings.md3Enabled.get());
                    break;
                case VIEW_MD3_ITEM: {
                    final boolean on = SharedSettings.md3Enabled.get();
                    Md3ItemCell cell = (Md3ItemCell) holder.itemView;
                    if (position == md3SliderRow) {
                        cell.set(LocaleController.getString(R.string.CgMd3Slider), SharedSettings.md3Slider.get(), true, on);
                    } else if (position == md3SwitchRow) {
                        cell.set(LocaleController.getString(R.string.CgMd3Switch), SharedSettings.md3Switches.get(), true, on);
                    } else if (position == md3PlayerRow) {
                        cell.set(LocaleController.getString(R.string.CgMd3Player), SharedSettings.md3Player.get(), true, on);
                    } else {
                        cell.set(LocaleController.getString(R.string.CgMd3Fab), SharedSettings.md3Fab.get(), false, on);
                    }
                    break;
                }
                default: {
                    String text;
                    if (position == menuInfoRow) {
                        text = LocaleController.getString(R.string.CgMenuNavigationInfo);
                    } else if (position == md3InfoRow) {
                        text = LocaleController.getString(R.string.CgMd3Info);
                    } else {
                        text = "Без нижней панели, с боковым меню.";
                    }
                    ((TextInfoPrivacyCell) holder.itemView).setText(text);
                    break;
                }
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position == designHeaderRow || position == menuHeaderRow || position == md3HeaderRow) {
                return VIEW_HEADER;
            } else if (position == toggleDesignRow) {
                return VIEW_CHECK;
            } else if (position == menuOrderRow || position == iconRow) {
                return VIEW_TEXT;
            } else if (position == md3MasterRow) {
                return VIEW_MD3_MASTER;
            } else if (md3Expanded && (position == md3SliderRow || position == md3SwitchRow || position == md3PlayerRow || position == md3FabRow)) {
                return VIEW_MD3_ITEM;
            }
            return VIEW_INFO;
        }
    }
}
