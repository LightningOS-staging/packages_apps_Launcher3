/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.views;

import static com.android.launcher3.util.Executors.MAIN_EXECUTOR;
import static com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Rect;
import android.net.Uri;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.launcher3.DeviceProfile;
import com.android.launcher3.Insettable;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;
import com.android.launcher3.util.Themes;

import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class LightningGlanceView extends LinearLayout implements Insettable {

    private static final String WEATHER_PACKAGE = "org.omnirom.omnijaws";
    private static final String WEATHER_UPDATE = WEATHER_PACKAGE + ".WEATHER_UPDATE";
    private static final Uri WEATHER_URI =
            Uri.parse("content://org.omnirom.omnijaws.provider/weather");
    private static final Uri WEATHER_SETTINGS_URI =
            Uri.parse("content://org.omnirom.omnijaws.provider/settings");
    private static final long EVENT_WINDOW = TimeUnit.HOURS.toMillis(12);
    private static final int REQUEST_CALENDAR = 3107;

    private static final class Weather {
        final int temperature;
        final int conditionCode;
        final String condition;

        Weather(int temperature, int conditionCode, String condition) {
            this.temperature = temperature;
            this.conditionCode = conditionCode;
            this.condition = condition;
        }
    }

    private static final class Event {
        final long id;
        final String title;
        final long begin;
        final long end;

        Event(long id, String title, long begin, long end) {
            this.id = id;
            this.title = title;
            this.begin = begin;
            this.end = end;
        }
    }

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    private TextView mDate;
    private View mWeather;
    private ImageView mWeatherIcon;
    private TextView mWeatherText;
    private View mSeparator;
    private View mEvent;
    private TextView mEventText;
    @Nullable private Event mCurrentEvent;
    private boolean mReserved;
    private boolean mRegistered;

    public LightningGlanceView(Context context) {
        this(context, null);
    }

    public LightningGlanceView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public static int reservedHeight(Context context, DeviceProfile grid) {
        if (grid.isVerticalBarLayout() || !LauncherPrefs.HOME_GLANCE.get(context)) {
            return 0;
        }
        return context.getResources().getDimensionPixelSize(R.dimen.glance_reserved_height);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mDate = findViewById(R.id.glance_date);
        mWeather = findViewById(R.id.glance_weather);
        mWeatherIcon = findViewById(R.id.glance_weather_icon);
        mWeatherText = findViewById(R.id.glance_weather_text);
        mSeparator = findViewById(R.id.glance_separator);
        mEvent = findViewById(R.id.glance_event);
        mEventText = findViewById(R.id.glance_event_text);

        if (!Themes.getAttrBoolean(getContext(), R.attr.isWorkspaceDarkText)) {
            final float radius = getResources().getDimension(R.dimen.glance_shadow_radius);
            final int shadow = getContext().getColor(R.color.glance_shadow);
            mDate.setShadowLayer(radius, 0, radius / 2f, shadow);
            mWeatherText.setShadowLayer(radius, 0, radius / 2f, shadow);
            mEventText.setShadowLayer(radius, 0, radius / 2f, shadow);
        }
        mWeatherIcon.setImageTintList(ColorStateList.valueOf(
                getContext().getColor(Themes.getAttrBoolean(getContext(),
                        R.attr.isWorkspaceDarkText) ? R.color.glance_sun_on_light
                        : R.color.glance_sun_on_dark)));

        mDate.setOnClickListener(v -> onDateClicked());
        mWeather.setOnClickListener(v -> start(new Intent(Intent.ACTION_MAIN).setComponent(
                new ComponentName(WEATHER_PACKAGE, WEATHER_PACKAGE + ".SettingsActivity"))));
        mEvent.setOnClickListener(v -> {
            final Event event = mCurrentEvent;
            if (event != null) {
                start(new Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(
                        CalendarContract.Events.CONTENT_URI, event.id))
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end));
            }
        });
        updateDate();
    }

    @Override
    public void setInsets(Rect insets) {
        final DeviceProfile grid = ActivityContext.lookupContext(getContext()).getDeviceProfile();
        final int height = reservedHeight(getContext(), grid);
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
        final Rect padding = grid.getWorkspaceProfile().getWorkspacePadding();
        final Rect cell = grid.getWorkspaceProfile().getCellLayoutPaddingPx();
        final int side = getResources().getDimensionPixelSize(R.dimen.glance_side_inset);
        lp.topMargin = Math.max(padding.top, insets.top);
        lp.leftMargin = padding.left + cell.left + side;
        lp.rightMargin = padding.right + cell.right + side;
        lp.height = Math.max(height, 1);
        setLayoutParams(lp);
        mReserved = height > 0;
        setVisibility(mReserved ? VISIBLE : GONE);
    }

    public boolean isReserved() {
        return mReserved;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!mRegistered) {
            final IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_TIME_TICK);
            filter.addAction(Intent.ACTION_TIME_CHANGED);
            filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            filter.addAction(Intent.ACTION_DATE_CHANGED);
            filter.addAction(WEATHER_UPDATE);
            getContext().registerReceiver(mReceiver, filter, Context.RECEIVER_EXPORTED);
            mRegistered = true;
        }
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mRegistered) {
            getContext().unregisterReceiver(mReceiver);
            mRegistered = false;
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus) {
            refresh();
        }
    }

    private void refresh() {
        if (getVisibility() == GONE) {
            return;
        }
        updateDate();
        final Context context = getContext().getApplicationContext();
        UI_HELPER_EXECUTOR.execute(() -> {
            final Weather weather = queryWeather(context);
            final Event event = queryEvent(context);
            MAIN_EXECUTOR.execute(() -> apply(weather, event));
        });
    }

    private void updateDate() {
        final Locale locale = getResources().getConfiguration().getLocales().get(0);
        final String pattern = DateFormat.getBestDateTimePattern(locale, "EEEMMMd");
        mDate.setText(DateFormat.format(pattern, System.currentTimeMillis()));
    }

    private void apply(@Nullable Weather weather, @Nullable Event event) {
        if (weather != null) {
            mWeatherIcon.setImageResource(iconFor(weather.conditionCode));
            mWeatherText.setText(getContext().getString(R.string.glance_temperature,
                    weather.temperature));
            mWeather.setContentDescription(TextUtils.isEmpty(weather.condition)
                    ? mWeatherText.getText()
                    : getContext().getString(R.string.glance_weather_description,
                            weather.temperature, weather.condition));
            mWeather.setVisibility(VISIBLE);
        } else {
            mWeather.setVisibility(GONE);
        }
        mCurrentEvent = event;
        if (event != null) {
            mEventText.setText(describe(event));
            mEvent.setVisibility(VISIBLE);
        } else {
            mEvent.setVisibility(GONE);
        }
        mSeparator.setVisibility(weather != null && event != null ? VISIBLE : GONE);
    }

    private CharSequence describe(Event event) {
        final long now = System.currentTimeMillis();
        if (event.begin <= now) {
            return getContext().getString(R.string.glance_event_now, event.title);
        }
        final long minutes = TimeUnit.MILLISECONDS.toMinutes(event.begin - now + 59_999);
        if (minutes < 60) {
            return getContext().getString(R.string.glance_event_soon, event.title, (int) minutes);
        }
        return getContext().getString(R.string.glance_event_at, event.title,
                DateFormat.getTimeFormat(getContext()).format(new Date(event.begin)));
    }

    private void onDateClicked() {
        if (getContext().checkSelfPermission(Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) {
            final Activity activity = ActivityContext.lookupContext(getContext()) instanceof
                    Activity a ? a : null;
            if (activity != null) {
                activity.requestPermissions(new String[] {Manifest.permission.READ_CALENDAR},
                        REQUEST_CALENDAR);
                return;
            }
        }
        start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR));
    }

    private void start(Intent intent) {
        try {
            getContext().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            refresh();
        }
    }

    private static int iconFor(int code) {
        switch (code) {
            case 0: case 1: case 2: case 3: case 4:
            case 37: case 38: case 39: case 45: case 47:
                return R.drawable.ic_ls_weather_storm;
            case 6: case 8: case 9: case 10: case 11: case 12:
            case 17: case 18: case 35: case 40:
                return R.drawable.ic_ls_weather_rainy;
            case 5: case 7: case 13: case 14: case 15: case 16:
            case 41: case 42: case 43: case 46:
                return R.drawable.ic_ls_weather_snowy;
            case 19: case 20: case 21: case 22:
                return R.drawable.ic_ls_weather_foggy;
            case 23: case 24: case 25: case 26: case 27: case 28:
                return R.drawable.ic_ls_weather_cloudy;
            case 31: case 33:
                return R.drawable.ic_ls_weather_night;
            case 32: case 34: case 36:
                return R.drawable.ic_ls_weather_sunny;
            default:
                return R.drawable.ic_ls_weather_partly_cloudy;
        }
    }

    @Nullable
    private static Weather queryWeather(Context context) {
        try {
            try (Cursor settings = context.getContentResolver().query(
                    WEATHER_SETTINGS_URI, null, null, null, null)) {
                if (settings != null && settings.moveToFirst()) {
                    final int enabled = settings.getColumnIndex("enabled");
                    if (enabled >= 0 && settings.getInt(enabled) == 0) {
                        return null;
                    }
                }
            }
            try (Cursor cursor = context.getContentResolver().query(
                    WEATHER_URI, null, null, null, null)) {
                if (cursor == null || !cursor.moveToFirst()) {
                    return null;
                }
                final int temperature = cursor.getColumnIndex("temperature");
                final int code = cursor.getColumnIndex("condition_code");
                final int condition = cursor.getColumnIndex("condition");
                if (temperature < 0 || cursor.isNull(temperature)) {
                    return null;
                }
                final float value = Float.parseFloat(cursor.getString(temperature));
                return new Weather(Math.round(value),
                        code >= 0 && !cursor.isNull(code) ? cursor.getInt(code) : -1,
                        condition >= 0 ? cursor.getString(condition) : null);
            }
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Nullable
    private static Event queryEvent(Context context) {
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) {
            return null;
        }
        final long now = System.currentTimeMillis();
        final Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(builder, now);
        ContentUris.appendId(builder, now + EVENT_WINDOW);
        final String[] projection = {
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
        };
        final String selection = CalendarContract.Instances.ALL_DAY + "=0 AND "
                + CalendarContract.Instances.VISIBLE + "=1 AND "
                + CalendarContract.Instances.SELF_ATTENDEE_STATUS + "!="
                + CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED + " AND "
                + CalendarContract.Instances.END + ">" + now;
        try (Cursor cursor = context.getContentResolver().query(builder.build(), projection,
                selection, null, CalendarContract.Instances.BEGIN + " ASC")) {
            while (cursor != null && cursor.moveToNext()) {
                final String title = cursor.getString(1);
                if (!TextUtils.isEmpty(title)) {
                    return new Event(cursor.getLong(0), title, cursor.getLong(2),
                            cursor.getLong(3));
                }
            }
        } catch (RuntimeException e) {
            return null;
        }
        return null;
    }
}
