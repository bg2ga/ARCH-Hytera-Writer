package com.ham.pdcwriter;

import android.app.Activity;
import android.os.Bundle;
import android.view.MotionEvent;

/**
 * Lightweight swipe-back support for small touchscreen radios.
 * Horizontal swipes on child pages navigate back; vertical scrolling remains intact.
 */
public abstract class SwipeBackActivity extends Activity {
    private float downX;
    private float downY;
    private boolean horizontalCandidate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                horizontalCandidate = false;
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (Math.abs(dx) > dp(18) && Math.abs(dx) > Math.abs(dy) * 1.25f) {
                    horizontalCandidate = true;
                }
                break;
            }
            case MotionEvent.ACTION_UP: {
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (horizontalCandidate && Math.abs(dx) >= dp(70) && Math.abs(dx) > Math.abs(dy) * 1.35f) {
                    onSwipeBack();
                    return true;
                }
                horizontalCandidate = false;
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                horizontalCandidate = false;
                break;
            default:
                break;
        }
        return super.dispatchTouchEvent(event);
    }

    protected void onSwipeBack() {
        onBackPressed();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
