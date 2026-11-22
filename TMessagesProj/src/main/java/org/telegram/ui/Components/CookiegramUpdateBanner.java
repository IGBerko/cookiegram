package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.CookiegramUpdater;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

/**
 * Card at the top of the screen: "Update available" with a download / install button and a progress bar.
 * Driven by {@link CookiegramUpdater}.
 */
public class CookiegramUpdateBanner extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {

    private final TextView titleView;
    private final TextView subtitleView;
    private final TextView actionView;
    private final ImageView closeView;
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private boolean shown;

    public CookiegramUpdateBanner(Context context) {
        super(context);
        setVisibility(GONE);
        setWillNotDraw(false);
        setElevation(AndroidUtilities.dp(6));

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(AndroidUtilities.dp(22));
        background.setColor(Theme.getColor(Theme.key_dialogBackground));
        background.setStroke(AndroidUtilities.dp(1), ColorUtils.setAlphaComponent(Theme.getColor(Theme.key_featuredStickers_addButton), 70));
        setBackground(background);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(10), AndroidUtilities.dp(8), AndroidUtilities.dp(14));
        addView(row, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        ImageView iconView = new ImageView(context);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iconView.setImageDrawable(context.getPackageManager().getApplicationIcon(context.getApplicationInfo()));
        iconView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), AndroidUtilities.dp(11));
            }
        });
        iconView.setClipToOutline(true);
        row.addView(iconView, LayoutHelper.createLinear(44, 44));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        row.addView(texts, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, 12, 0, 8, 0));

        titleView = new TextView(context);
        titleView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        subtitleView = new TextView(context);
        subtitleView.setTextColor(Theme.getColor(Theme.key_dialogTextGray2));
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        subtitleView.setSingleLine(true);
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));

        actionView = new TextView(context);
        actionView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        actionView.setTypeface(AndroidUtilities.bold());
        actionView.setTextColor(Theme.getColor(Theme.key_featuredStickers_buttonText));
        actionView.setGravity(Gravity.CENTER);
        actionView.setPadding(AndroidUtilities.dp(16), 0, AndroidUtilities.dp(16), 0);
        actionView.setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(18), Theme.getColor(Theme.key_featuredStickers_addButton), Theme.getColor(Theme.key_featuredStickers_addButtonPressed)));
        actionView.setOnClickListener(v -> CookiegramUpdater.startDownload());
        row.addView(actionView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 36));

        closeView = new ImageView(context);
        closeView.setScaleType(ImageView.ScaleType.CENTER);
        closeView.setImageResource(R.drawable.msg_close);
        closeView.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_dialogTextGray2), PorterDuff.Mode.SRC_IN));
        closeView.setOnClickListener(v -> CookiegramUpdater.dismiss());
        row.addView(closeView, LayoutHelper.createLinear(36, 36, 4, 0, 0, 0));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.cookiegramUpdateChanged);
        update();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.cookiegramUpdateChanged);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.cookiegramUpdateChanged) {
            update();
        }
    }

    private void update() {
        final CookiegramUpdater.Update update = CookiegramUpdater.getPending();
        if (update == null) {
            hide();
            return;
        }
        final int state = CookiegramUpdater.getState();
        final boolean busy = state == CookiegramUpdater.STATE_RESOLVING || state == CookiegramUpdater.STATE_DOWNLOADING;

        titleView.setText(LocaleController.getString(R.string.CgUpdateTitle));
        String subtitle = LocaleController.formatString("CgUpdateVersion", R.string.CgUpdateVersion, update.version);
        if (!TextUtils.isEmpty(update.text)) {
            int lineEnd = update.text.indexOf('\n');
            subtitle += " · " + (lineEnd > 0 ? update.text.substring(0, lineEnd) : update.text);
        }
        subtitleView.setText(subtitle);

        if (state == CookiegramUpdater.STATE_DOWNLOADING) {
            actionView.setText(Math.round(CookiegramUpdater.getProgress() * 100) + "%");
        } else if (state == CookiegramUpdater.STATE_RESOLVING) {
            actionView.setText("…");
        } else if (state == CookiegramUpdater.STATE_READY) {
            actionView.setText(LocaleController.getString(R.string.CgUpdateInstall));
        } else if (state == CookiegramUpdater.STATE_ERROR) {
            actionView.setText(LocaleController.getString(R.string.CgUpdateRetry));
        } else {
            actionView.setText(LocaleController.getString(R.string.CgUpdateDownload));
        }
        actionView.setEnabled(!busy);
        actionView.setAlpha(busy ? 0.75f : 1f);
        closeView.setVisibility(busy ? GONE : VISIBLE);
        show();
        invalidate();
    }

    private void show() {
        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp instanceof MarginLayoutParams) {
            int top = AndroidUtilities.statusBarHeight + AndroidUtilities.dp(8);
            if (((MarginLayoutParams) lp).topMargin != top) {
                ((MarginLayoutParams) lp).topMargin = top;
                requestLayout();
            }
        }
        if (shown) {
            return;
        }
        shown = true;
        setVisibility(VISIBLE);
        setTranslationY(-AndroidUtilities.dp(140));
        animate().translationY(0).setDuration(280).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
    }

    private void hide() {
        if (!shown) {
            return;
        }
        shown = false;
        animate().translationY(-(getHeight() + AndroidUtilities.dp(60))).setDuration(220).setInterpolator(CubicBezierInterpolator.DEFAULT).withEndAction(() -> {
            if (!shown) {
                setVisibility(GONE);
            }
        }).start();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (CookiegramUpdater.getState() != CookiegramUpdater.STATE_DOWNLOADING) {
            return;
        }
        final int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
        final float left = AndroidUtilities.dp(16);
        final float right = getWidth() - AndroidUtilities.dp(16);
        final float top = getHeight() - AndroidUtilities.dp(10);
        final float bottom = top + AndroidUtilities.dp(3);
        barPaint.setColor(ColorUtils.setAlphaComponent(accent, 50));
        barRect.set(left, top, right, bottom);
        canvas.drawRoundRect(barRect, AndroidUtilities.dp(1.5f), AndroidUtilities.dp(1.5f), barPaint);
        barPaint.setColor(accent);
        barRect.set(left, top, left + (right - left) * CookiegramUpdater.getProgress(), bottom);
        canvas.drawRoundRect(barRect, AndroidUtilities.dp(1.5f), AndroidUtilities.dp(1.5f), barPaint);
    }
}
