package com.example.grammarhaeboja;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.animation.TranslateAnimation;
import android.widget.ViewFlipper;

@SuppressLint("ViewConstructor") // The home screen creates the pager in code with its tab listener.
final class HomeSlides extends ViewFlipper {
    interface PageListener { void changed(int page); }

    private final int touchSlop;
    private final PageListener listener;
    private float startX;
    private float startY;
    private boolean dragging;

    HomeSlides(Context context, PageListener listener) {
        super(context);
        this.listener = listener;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    void select(int page, boolean animate) {
        int direction = page > getDisplayedChild() ? 1 : -1;
        if (animate && page != getDisplayedChild()) {
            setInAnimation(slide(direction, 0));
            setOutAnimation(slide(0, -direction));
        } else {
            setInAnimation(null);
            setOutAnimation(null);
        }
        setDisplayedChild(page);
        listener.changed(page);
    }

    private TranslateAnimation slide(int from, int to) {
        TranslateAnimation animation = new TranslateAnimation(
                TranslateAnimation.RELATIVE_TO_SELF, from,
                TranslateAnimation.RELATIVE_TO_SELF, to,
                TranslateAnimation.RELATIVE_TO_SELF, 0,
                TranslateAnimation.RELATIVE_TO_SELF, 0);
        animation.setDuration(220);
        return animation;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            startX = event.getX();
            startY = event.getY();
            dragging = false;
        } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float dx = Math.abs(event.getX() - startX);
            dragging = dx > touchSlop && dx > Math.abs(event.getY() - startY) * 1.5f;
            return dragging;
        }
        return false;
    }

    @SuppressLint("ClickableViewAccessibility") // The two focusable tabs also expose page navigation.
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_UP && dragging) {
            float dx = event.getX() - startX;
            if (Math.abs(dx) >= touchSlop * 3) select(dx < 0 ? 1 : 0, true);
            dragging = false;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) dragging = false;
        return true;
    }
}
