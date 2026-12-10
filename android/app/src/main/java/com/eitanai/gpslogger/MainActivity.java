package com.eitanai.gpslogger;

import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity implements LocationListener, SensorEventListener {

    private static final int BG = Color.parseColor("#222222");
    private static final int WHITE = Color.parseColor("#DDDDDD");
    private static final int BLUE = Color.parseColor("#4A90E2");
    private static final int ORANGE = Color.parseColor("#F0A030");
    private static final int REQ_LOCATION = 1;

    private LinearLayout main;
    private LinearLayout satList;
    private TextView status, coords, lon, lat, alt, acc, altAcc, spd, hdg, dir, time, sats, fixes;

    private LocationManager lm;
    private SensorManager sm;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;

    private boolean hideCoords, kmh, listening;
    private Location last;
    private int fixCount;

    private final GnssStatus.Callback gnss = new GnssStatus.Callback() {
        @Override
        public void onSatelliteStatusChanged(GnssStatus s) {
            showSatellites(s);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        hideCoords = prefs.getBoolean("hideCoords", false);
        kmh = prefs.getBoolean("kmh", false);
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // Keep the app out from under the phone's status bar and navigation bar.
        android.widget.FrameLayout outer = new android.widget.FrameLayout(this);
        outer.setBackgroundColor(Color.BLACK);
        outer.addView(root);
        outer.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });

        TextView bar = new TextView(this);
        bar.setText("GPS Logger");
        bar.setTextColor(Color.parseColor("#BDBDBD"));
        bar.setBackgroundColor(Color.parseColor("#9E9E9E"));
        bar.setTypeface(Typeface.DEFAULT_BOLD);
        bar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        bar.setPadding(dp(12), dp(11), dp(12), dp(11));
        root.addView(bar);

        ScrollView scroll = new ScrollView(this);
        main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(1), dp(4), dp(1), dp(16));
        scroll.addView(main);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        line("Help:", BLUE, true);
        status = line("1. Please wait for GPS positioning...", BLUE, true);
        coords = line("Coordinates: ", WHITE, false);
        lon = line("Longitude: ", WHITE, false);
        lat = line("Latitude: ", WHITE, false);
        alt = line("Altitude: ", WHITE, false);
        acc = line("Accuracy: ", WHITE, false);
        altAcc = line("Altitude accuracy: ", WHITE, false);
        spd = line("Speed: ", WHITE, false);
        hdg = line("Heading (compass): waiting for compass...", WHITE, false);
        dir = line("Direction of travel: ", WHITE, false);
        time = line("Last fix: ", WHITE, false);
        sats = line("Number of satellites detected: 0", ORANGE, false);
        fixes = line("Number of fixes received: 0", ORANGE, false);

        satList = new LinearLayout(this);
        satList.setOrientation(LinearLayout.VERTICAL);
        satList.setPadding(dp(3), dp(18), 0, 0);
        main.addView(satList);

        // Tap the coordinates line to hide/show your location
        coords.setOnClickListener(v -> {
            hideCoords = !hideCoords;
            prefs.edit().putBoolean("hideCoords", hideCoords).apply();
            showLocation();
        });
        // Tap the speed line to switch between m/s and km/h
        spd.setOnClickListener(v -> {
            kmh = !kmh;
            prefs.edit().putBoolean("kmh", kmh).apply();
            showLocation();
        });

        setContentView(outer);
        showLocation();
    }

    private TextView line(String text, int color, boolean italic) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        t.setLineSpacing(0, 1.25f);
        t.setPadding(0, dp(2), 0, dp(2));
        if (italic) t.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        main.addView(t);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Sensor rot = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rot != null) {
            sm.registerListener(this, rot, SensorManager.SENSOR_DELAY_UI);
        } else {
            hdg.setText("Heading (compass): no compass on this phone");
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            startGps();
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sm.unregisterListener(this);
        stopGps();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code != REQ_LOCATION) return;
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            startGps();
        } else {
            status.setText("1. Error: Location permission denied");
        }
    }

    private void startGps() {
        if (listening) return;
        try {
            if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                status.setText("1. Error: Location is turned off");
            }
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
            // Wi-Fi / cell tower position, used until GPS has enough satellites.
            String rough = roughProvider();
            if (rough != null) {
                lm.requestLocationUpdates(rough, 1000, 0, this, Looper.getMainLooper());
                Location known = lm.getLastKnownLocation(rough);
                if (known != null && last == null) onLocationChanged(known);
            }
            lm.registerGnssStatusCallback(gnss, handler);
            listening = true;
        } catch (SecurityException e) {
            status.setText("1. Error: Location permission denied");
        }
    }

    private void stopGps() {
        if (!listening) return;
        lm.removeUpdates(this);
        lm.unregisterGnssStatusCallback(gnss);
        listening = false;
    }

    // ---- Location ----

    private long lastGpsFix;

    private String roughProvider() {
        java.util.List<String> all = lm.getAllProviders();
        if (Build.VERSION.SDK_INT >= 31 && all.contains(LocationManager.FUSED_PROVIDER)) {
            return LocationManager.FUSED_PROVIDER;
        }
        if (all.contains(LocationManager.NETWORK_PROVIDER)) return LocationManager.NETWORK_PROVIDER;
        return null;
    }

    private static boolean isGps(Location l) {
        return LocationManager.GPS_PROVIDER.equals(l.getProvider());
    }

    @Override
    public void onLocationChanged(Location l) {
        if (isGps(l)) {
            lastGpsFix = System.currentTimeMillis();
        } else if (System.currentTimeMillis() - lastGpsFix < 10000) {
            return; // GPS is working, ignore the rougher position
        }
        last = l;
        fixCount++;
        status.setText(isGps(l) ? "1. GPS positioning OK"
                : "1. Rough position from Wi-Fi/cell, waiting for GPS...");
        showLocation();
    }

    @Override
    public void onProviderEnabled(String provider) {
        status.setText("1. Please wait for GPS positioning...");
    }

    @Override
    public void onProviderDisabled(String provider) {
        status.setText("1. Error: Location is turned off");
    }

    @Override
    public void onStatusChanged(String provider, int s, Bundle extras) {
    }

    private void showLocation() {
        Location l = last;
        lon.setVisibility(hideCoords ? View.GONE : View.VISIBLE);
        lat.setVisibility(hideCoords ? View.GONE : View.VISIBLE);
        if (hideCoords) {
            coords.setText("Coordinates: hidden (tap to show)");
        } else {
            coords.setText("Coordinates: " + (l == null ? ""
                    : String.format(Locale.US, "%.6f, %.6f", l.getLatitude(), l.getLongitude())));
        }
        String speedText = l == null || !l.hasSpeed() ? "unknown"
                : kmh ? String.format(Locale.US, "%.2f km/h", l.getSpeed() * 3.6f)
                : String.format(Locale.US, "%.2f m/s", l.getSpeed());
        spd.setText("Speed: " + speedText);
        if (l == null) return;

        lon.setText("Longitude: " + dms(l.getLongitude(), "E", "W"));
        lat.setText("Latitude: " + dms(l.getLatitude(), "N", "S"));
        alt.setText("Altitude: " + (l.hasAltitude() ? String.format(Locale.US, "%.2f m", l.getAltitude()) : "unknown"));
        acc.setText("Accuracy: " + (l.hasAccuracy() ? String.format(Locale.US, "%.2f m", l.getAccuracy()) : "unknown"));
        String va = "not provided by this phone";
        if (Build.VERSION.SDK_INT >= 26 && l.hasVerticalAccuracy()) {
            va = String.format(Locale.US, "%.2f m", l.getVerticalAccuracyMeters());
        }
        altAcc.setText("Altitude accuracy: " + va);
        dir.setText("Direction of travel: " + (l.hasBearing() ? Math.round(l.getBearing()) + "°" : "unknown"));
        time.setText("Last fix: " + DateFormat.getTimeInstance(DateFormat.MEDIUM).format(new Date(l.getTime()))
                + (isGps(l) ? " (GPS)" : " (Wi-Fi/cell)"));
        fixes.setText("Number of fixes received: " + fixCount);
    }

    private static String dms(double deg, String pos, String neg) {
        String hemi = deg >= 0 ? pos : neg;
        deg = Math.abs(deg);
        int d = (int) Math.floor(deg);
        double mFull = (deg - d) * 60;
        int m = (int) Math.floor(mFull);
        int s = (int) Math.round((mFull - m) * 60);
        if (s == 60) { s = 0; m++; }
        if (m == 60) { m = 0; d++; }
        return d + "°" + m + "’" + s + "”" + hemi;
    }

    // ---- Satellites ----

    private static String constellation(int type) {
        switch (type) {
            case GnssStatus.CONSTELLATION_GPS: return "GPS";
            case GnssStatus.CONSTELLATION_GLONASS: return "GLONASS";
            case GnssStatus.CONSTELLATION_GALILEO: return "Galileo";
            case GnssStatus.CONSTELLATION_BEIDOU: return "BeiDou";
            case GnssStatus.CONSTELLATION_QZSS: return "QZSS";
            case GnssStatus.CONSTELLATION_SBAS: return "SBAS";
            case 7: return "IRNSS";
            default: return "Unknown";
        }
    }

    private void showSatellites(GnssStatus s) {
        int count = s.getSatelliteCount();
        int used = 0;
        for (int i = 0; i < count; i++) if (s.usedInFix(i)) used++;
        sats.setText("Number of satellites detected: " + count + " (used in fix: " + used + ")");

        while (satList.getChildCount() < count) {
            TextView t = new TextView(this);
            t.setTextColor(ORANGE);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            t.setSingleLine(true);
            satList.addView(t);
        }
        while (satList.getChildCount() > count) {
            satList.removeViewAt(satList.getChildCount() - 1);
        }
        for (int i = 0; i < count; i++) {
            ((TextView) satList.getChildAt(i)).setText(String.format(Locale.US,
                    "GpsSatellite%d SNR:%.1f %s#%d%s",
                    i, s.getCn0DbHz(i), constellation(s.getConstellationType(i)), s.getSvid(i),
                    s.usedInFix(i) ? " USED" : ""));
        }
    }

    // ---- Compass ----

    private final float[] rot = new float[9];
    private final float[] remapped = new float[9];
    private final float[] orient = new float[3];
    private long lastCompassUpdate;

    @Override
    public void onSensorChanged(SensorEvent e) {
        long now = System.currentTimeMillis();
        if (now - lastCompassUpdate < 200) return;
        lastCompassUpdate = now;

        SensorManager.getRotationMatrixFromVector(rot, e.values);
        float[] m = rot;
        // rot[8] is how flat the phone is: near 1 = flat, near 0 = held upright.
        if (Math.abs(rot[8]) < 0.7f) {
            // Held up: use the direction the back camera points.
            SensorManager.remapCoordinateSystem(rot, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped);
            m = remapped;
        }
        SensorManager.getOrientation(m, orient);
        double h = (Math.toDegrees(orient[0]) + 360) % 360;
        String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        hdg.setText("Heading (compass): " + Math.round(h) % 360 + "° " + names[(int) Math.round(h / 45) % 8]);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }
}
