package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.CookiegramDrawerConfig;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;

/**
 * "In-app navigation": reorder, hide/show side menu items and add dividers.
 * Tap an item - hide/show, hold (or drag the handle) - reorder, tap a divider - remove it.
 */
public class CookiegramMenuOrderActivity extends BaseFragment {

    private static final int VIEW_HEADER = 0, VIEW_ITEM = 1, VIEW_ACTION = 2, VIEW_INFO = 3;

    private final ArrayList<CookiegramDrawerConfig.Entry> entries = new ArrayList<>();

    private RecyclerListView listView;
    private ListAdapter adapter;
    private ItemTouchHelper itemTouchHelper;

    // rows: 0 = header, 1..n = entries, n+1 = add divider, n+2 = reset, n+3 = hint
    private int addDividerRow() {
        return entries.size() + 1;
    }

    private int resetRow() {
        return entries.size() + 2;
    }

    private int infoRow() {
        return entries.size() + 3;
    }

    @Override
    public boolean onFragmentCreate() {
        entries.clear();
        entries.addAll(CookiegramDrawerConfig.load());
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonDrawable(new BackDrawable(false));
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.CgMenuNavigation));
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

        itemTouchHelper = new ItemTouchHelper(new TouchHelperCallback());
        itemTouchHelper.attachToRecyclerView(listView);

        listView.setOnItemClickListener((view, position) -> {
            if (position >= 1 && position <= entries.size()) {
                int index = position - 1;
                CookiegramDrawerConfig.Entry entry = entries.get(index);
                if (entry.isDivider()) {
                    entries.remove(index);
                    adapter.notifyItemRemoved(position);
                    adapter.notifyItemRangeChanged(position, adapter.getItemCount() - position);
                } else {
                    entry.hidden = !entry.hidden;
                    adapter.notifyItemChanged(position);
                }
                saveAndRefresh();
            } else if (position == addDividerRow()) {
                entries.add(new CookiegramDrawerConfig.Entry(CookiegramDrawerConfig.DIVIDER, false));
                adapter.notifyItemInserted(entries.size());
                adapter.notifyItemRangeChanged(entries.size(), adapter.getItemCount() - entries.size());
                listView.smoothScrollToPosition(entries.size());
                saveAndRefresh();
            } else if (position == resetRow()) {
                CookiegramDrawerConfig.reset();
                entries.clear();
                entries.addAll(CookiegramDrawerConfig.load());
                adapter.notifyDataSetChanged();
                refreshDrawer();
            }
        });
        return fragmentView;
    }

    private void saveAndRefresh() {
        CookiegramDrawerConfig.save(entries);
        refreshDrawer();
    }

    private void refreshDrawer() {
        if (LaunchActivity.instance != null) {
            LaunchActivity.instance.refreshDrawerMenu();
        }
    }

    private class EntryCell extends FrameLayout {

        private final ImageView iconView;
        private final TextView textView;
        final ImageView handleView;
        private boolean needDivider;

        EntryCell(Context context) {
            super(context);
            setWillNotDraw(false);
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

            iconView = new ImageView(context);
            iconView.setScaleType(ImageView.ScaleType.CENTER);
            iconView.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon), PorterDuff.Mode.SRC_IN));
            addView(iconView, LayoutHelper.createFrame(24, 24, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL, 18, 0, 18, 0));

            textView = new TextView(context);
            textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            textView.setSingleLine(true);
            textView.setEllipsize(TextUtils.TruncateAt.END);
            textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL, 64, 0, 56, 0));

            handleView = new ImageView(context);
            handleView.setImageResource(R.drawable.list_reorder);
            handleView.setScaleType(ImageView.ScaleType.CENTER);
            handleView.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_stickers_menu), PorterDuff.Mode.SRC_IN));
            addView(handleView, LayoutHelper.createFrame(48, 48, (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL, 6, 0, 6, 0));
        }

        void set(CookiegramDrawerConfig.Entry entry, boolean divider) {
            needDivider = divider;
            textView.setText(LocaleController.getString(CookiegramDrawerConfig.titleRes(entry.id)));
            iconView.setImageResource(CookiegramDrawerConfig.iconRes(entry.id));
            float alpha = entry.hidden ? 0.4f : 1f;
            iconView.setAlpha(alpha);
            textView.setAlpha(alpha);
            setWillNotDraw(!divider);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(50) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (needDivider) {
                canvas.drawLine(LocaleController.isRTL ? 0 : AndroidUtilities.dp(64), getMeasuredHeight() - 1, getMeasuredWidth() - (LocaleController.isRTL ? AndroidUtilities.dp(64) : 0), getMeasuredHeight() - 1, Theme.dividerPaint);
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
            return entries.size() + 4;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            return type == VIEW_ITEM || type == VIEW_ACTION;
        }

        @Override
        public int getItemViewType(int position) {
            if (position == 0) {
                return VIEW_HEADER;
            } else if (position <= entries.size()) {
                return VIEW_ITEM;
            } else if (position == infoRow()) {
                return VIEW_INFO;
            }
            return VIEW_ACTION;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case VIEW_HEADER:
                    view = new HeaderCell(context);
                    view.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
                    break;
                case VIEW_ITEM:
                    view = new EntryCell(context);
                    break;
                case VIEW_ACTION:
                    view = new TextCell(context);
                    view.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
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
                    ((HeaderCell) holder.itemView).setText(LocaleController.getString(R.string.CgMenuItems));
                    break;
                case VIEW_ITEM: {
                    EntryCell cell = (EntryCell) holder.itemView;
                    cell.set(entries.get(position - 1), position < entries.size());
                    cell.handleView.setOnTouchListener((v, event) -> {
                        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                            itemTouchHelper.startDrag(holder);
                        }
                        return false;
                    });
                    break;
                }
                case VIEW_ACTION: {
                    TextCell cell = (TextCell) holder.itemView;
                    if (position == addDividerRow()) {
                        cell.setColors(Theme.key_windowBackgroundWhiteBlueIcon, Theme.key_windowBackgroundWhiteBlueText4);
                        cell.setTextAndIcon(LocaleController.getString(R.string.CgMenuAddDivider), R.drawable.msg_add, true);
                    } else {
                        cell.setColors(Theme.key_windowBackgroundWhiteGrayIcon, Theme.key_windowBackgroundWhiteBlackText);
                        cell.setTextAndIcon(LocaleController.getString(R.string.CgMenuReset), R.drawable.msg_customize, false);
                    }
                    break;
                }
                default:
                    ((TextInfoPrivacyCell) holder.itemView).setText(LocaleController.getString(R.string.CgMenuHint));
                    break;
            }
        }

        void move(int fromPosition, int toPosition) {
            CookiegramDrawerConfig.Entry moved = entries.remove(fromPosition - 1);
            entries.add(toPosition - 1, moved);
            notifyItemMoved(fromPosition, toPosition);
        }
    }

    private class TouchHelperCallback extends ItemTouchHelper.Callback {

        @Override
        public boolean isLongPressDragEnabled() {
            return true;
        }

        @Override
        public int getMovementFlags(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder) {
            if (viewHolder.getItemViewType() != VIEW_ITEM) {
                return makeMovementFlags(0, 0);
            }
            return makeMovementFlags(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0);
        }

        @Override
        public boolean onMove(RecyclerView recyclerView, RecyclerView.ViewHolder source, RecyclerView.ViewHolder target) {
            if (target.getItemViewType() != VIEW_ITEM) {
                return false;
            }
            adapter.move(source.getAdapterPosition(), target.getAdapterPosition());
            return true;
        }

        @Override
        public void onSelectedChanged(RecyclerView.ViewHolder viewHolder, int actionState) {
            if (actionState != ItemTouchHelper.ACTION_STATE_IDLE) {
                listView.cancelClickRunnables(false);
                if (viewHolder != null) {
                    viewHolder.itemView.setPressed(true);
                }
            }
            super.onSelectedChanged(viewHolder, actionState);
        }

        @Override
        public void onSwiped(RecyclerView.ViewHolder viewHolder, int direction) {
        }

        @Override
        public void clearView(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder) {
            super.clearView(recyclerView, viewHolder);
            viewHolder.itemView.setPressed(false);
            // the divider line of the last item depends on its position
            AndroidUtilities.runOnUIThread(() -> {
                if (adapter != null) {
                    adapter.notifyDataSetChanged();
                }
            });
            saveAndRefresh();
        }
    }
}
