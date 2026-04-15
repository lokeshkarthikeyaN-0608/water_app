package com.example.miniii;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private TextInputEditText etDailyGoal, etFrequency, etLogAmount;
    private Button btnSaveProfile, btnLogWater, btnReset;
    private ProgressBar progressBar;
    private TextView tvProgress, tvGoalStatus, tvLastUpdated;

    private SharedPreferences sharedPreferences;
    private static final String PREFS_NAME = "HydromatePrefs";
    private static final String KEY_GOAL = "dailyGoal";
    private static final String KEY_FREQUENCY = "reminderFrequency";
    private static final String KEY_CURRENT_TOTAL = "currentTotal";
    private static final String KEY_LAST_LOGGED = "lastLoggedTime";
    private static final int NOTIFICATION_PERMISSION_CODE = 101;
    private static final String CHANNEL_ID = "AQUATRAIL_BEGIN_CHANNEL";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        etDailyGoal = findViewById(R.id.etDailyGoal);
        etFrequency = findViewById(R.id.etFrequency);
        etLogAmount = findViewById(R.id.etLogAmount);
        btnSaveProfile = findViewById(R.id.btnSaveProfile);
        btnLogWater = findViewById(R.id.btnLogWater);
        btnReset = findViewById(R.id.btnReset);
        progressBar = findViewById(R.id.progressBar);
        tvProgress = findViewById(R.id.tvProgress);
        tvGoalStatus = findViewById(R.id.tvGoalStatus);
        tvLastUpdated = findViewById(R.id.tvLastUpdated);

        // Load saved values
        int savedGoal = sharedPreferences.getInt(KEY_GOAL, 2000);
        int savedFreq = sharedPreferences.getInt(KEY_FREQUENCY, 2);
        String lastLogged = sharedPreferences.getString(KEY_LAST_LOGGED, "Never");
        
        etDailyGoal.setText(String.valueOf(savedGoal));
        etFrequency.setText(String.valueOf(savedFreq));
        tvLastUpdated.setText("Last logged: " + lastLogged);

        updateUI();

        btnSaveProfile.setOnClickListener(v -> saveProfile());
        btnLogWater.setOnClickListener(v -> logWater());
        btnReset.setOnClickListener(v -> resetProgress());

        requestNotificationPermission();
        createNotificationChannel();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "AquaTrail Start", NotificationManager.IMPORTANCE_HIGH);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void showStartNotification() {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Hydromate")
                .setContentText("AquaTrail is begin now")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(2, builder.build());
        }
    }

    private void showLogNotification(int amount) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Hydromate - Intake Logged")
                .setContentText("Water added: " + amount + "ml")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(3, builder.build());
        }
    }

    private void saveProfile() {
        String goalStr = etDailyGoal.getText().toString();
        String freqStr = etFrequency.getText().toString();

        if (goalStr.isEmpty() || freqStr.isEmpty()) {
            Toast.makeText(this, "Please fill all profile fields", Toast.LENGTH_SHORT).show();
            return;
        }

        int goal = Integer.parseInt(goalStr);
        int freq = Integer.parseInt(freqStr);

        sharedPreferences.edit()
                .putInt(KEY_GOAL, goal)
                .putInt(KEY_FREQUENCY, freq)
                .apply();

        updateUI();
        scheduleNotifications();
        showStartNotification();
        Toast.makeText(this, "Settings Updated!", Toast.LENGTH_SHORT).show();
    }

    private void logWater() {
        String amountStr = etLogAmount.getText().toString();
        if (amountStr.isEmpty()) return;

        int amount = Integer.parseInt(amountStr);
        int currentTotal = sharedPreferences.getInt(KEY_CURRENT_TOTAL, 0);
        currentTotal += amount;

        String currentTime = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());

        sharedPreferences.edit()
                .putInt(KEY_CURRENT_TOTAL, currentTotal)
                .putString(KEY_LAST_LOGGED, currentTime)
                .apply();
        
        etLogAmount.setText("");
        tvLastUpdated.setText("Last logged: " + currentTime);

        updateUI();
        showLogNotification(amount);
        checkGoalAchieved();
        scheduleNotifications();
    }

    private void resetProgress() {
        sharedPreferences.edit()
                .putInt(KEY_CURRENT_TOTAL, 0)
                .putString(KEY_LAST_LOGGED, "Never")
                .apply();
        
        tvLastUpdated.setText("Last logged: Never");
        updateUI();
        scheduleNotifications();
        Toast.makeText(this, "Progress Reset!", Toast.LENGTH_SHORT).show();
    }

    private void updateUI() {
        int goal = sharedPreferences.getInt(KEY_GOAL, 2000);
        int currentTotal = sharedPreferences.getInt(KEY_CURRENT_TOTAL, 0);

        progressBar.setMax(goal);
        progressBar.setProgress(currentTotal);
        tvProgress.setText(currentTotal + " / " + goal + " ml");

        if (currentTotal >= goal) {
            tvGoalStatus.setVisibility(View.VISIBLE);
        } else {
            tvGoalStatus.setVisibility(View.GONE);
        }
    }

    private void checkGoalAchieved() {
        int goal = sharedPreferences.getInt(KEY_GOAL, 2000);
        int currentTotal = sharedPreferences.getInt(KEY_CURRENT_TOTAL, 0);

        if (currentTotal >= goal) {
            cancelNotifications();
            Intent intent = new Intent(this, GoalAchievedActivity.class);
            startActivity(intent);
        }
    }

    private void scheduleNotifications() {
        int freq = sharedPreferences.getInt(KEY_FREQUENCY, 2);
        int goal = sharedPreferences.getInt(KEY_GOAL, 2000);
        int currentTotal = sharedPreferences.getInt(KEY_CURRENT_TOTAL, 0);

        if (currentTotal >= goal) return;

        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, NotificationReceiver.class);
        intent.putExtra("currentAmount", currentTotal);
        intent.putExtra("goalAmount", goal);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        long interval = (long) freq * 60 * 60 * 1000;
        long triggerTime = System.currentTimeMillis() + interval;

        if (alarmManager != null) {
            alarmManager.setInexactRepeating(AlarmManager.RTC_WAKEUP, triggerTime, interval, pendingIntent);
        }
    }

    private void cancelNotifications() {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, NotificationReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (alarmManager != null) {
            alarmManager.cancel(pendingIntent);
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION_CODE);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == NOTIFICATION_PERMISSION_CODE && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            scheduleNotifications();
        }
    }
}