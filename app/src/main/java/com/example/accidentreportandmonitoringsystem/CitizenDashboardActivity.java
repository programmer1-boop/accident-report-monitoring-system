package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import com.example.accidentreportandmonitoringsystem.fragments.CitizenAlertsFragment;
import com.example.accidentreportandmonitoringsystem.fragments.CitizenHomeFragment;
import com.example.accidentreportandmonitoringsystem.fragments.CitizenProfileFragment;
import com.example.accidentreportandmonitoringsystem.fragments.CitizenReportsFragment;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;

public class CitizenDashboardActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private LinearLayout navHome, navReports, navNotifications, navProfile, navCenterReportSlot;
    private FrameLayout fabCameraReport;
    private TextView tvUserGreeting, tvHeaderSubtitle;

    private FrameLayout bgHome, bgReports, bgNotifications, bgProfile;
    private ImageView ivHome, ivReports, ivNotifications, ivProfile;
    private TextView tvNavHome, tvNavReports, tvNavNotifications, tvNavProfile;

    private CitizenHomeFragment homeFragment;
    private CitizenReportsFragment reportsFragment;
    private CitizenAlertsFragment alertsFragment;
    private CitizenProfileFragment profileFragment;
    private FragmentManager fm;
    private Fragment activeFragment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.parseColor("#F4F7FB")));
        setContentView(R.layout.activity_citizen_dashboard);

        sessionManager = new SessionManager(this);

        navHome = findViewById(R.id.navHome);
        navReports = findViewById(R.id.navReports);
        navNotifications = findViewById(R.id.navNotifications);
        navProfile = findViewById(R.id.navProfile);
        navCenterReportSlot = findViewById(R.id.navCenterReportSlot);
        fabCameraReport = findViewById(R.id.fabCameraReport);
        tvUserGreeting = findViewById(R.id.tvUserGreeting);
        tvHeaderSubtitle = findViewById(R.id.tvHeaderSubtitle);

        bgHome = findViewById(R.id.bgHome);
        bgReports = findViewById(R.id.bgReports);
        bgNotifications = findViewById(R.id.bgNotifications);
        bgProfile = findViewById(R.id.bgProfile);

        ivHome = findViewById(R.id.ivHome);
        ivReports = findViewById(R.id.ivReports);
        ivNotifications = findViewById(R.id.ivNotifications);
        ivProfile = findViewById(R.id.ivProfile);

        tvNavHome = findViewById(R.id.tvNavHome);
        tvNavReports = findViewById(R.id.tvNavReports);
        tvNavNotifications = findViewById(R.id.tvNavNotifications);
        tvNavProfile = findViewById(R.id.tvNavProfile);

        ImageButton ibBell = findViewById(R.id.ibCitizenHeaderBell);
        if (ibBell != null) {
            ibBell.setOnClickListener(v -> openTab(2));
        }

        if (tvUserGreeting != null) {
            tvUserGreeting.setText("Hello, " + sessionManager.getUserName());
        }

        setupBottomNavigation();

        fm = getSupportFragmentManager();
        homeFragment = (CitizenHomeFragment) fm.findFragmentByTag("home");
        reportsFragment = (CitizenReportsFragment) fm.findFragmentByTag("reports");
        alertsFragment = (CitizenAlertsFragment) fm.findFragmentByTag("alerts");
        profileFragment = (CitizenProfileFragment) fm.findFragmentByTag("profile");

        if (homeFragment == null) {
            homeFragment = new CitizenHomeFragment();
            reportsFragment = new CitizenReportsFragment();
            alertsFragment = new CitizenAlertsFragment();
            profileFragment = new CitizenProfileFragment();

            fm.beginTransaction()
                    .add(R.id.fragmentContainer, profileFragment, "profile")
                    .hide(profileFragment)
                    .add(R.id.fragmentContainer, alertsFragment, "alerts")
                    .hide(alertsFragment)
                    .add(R.id.fragmentContainer, reportsFragment, "reports")
                    .hide(reportsFragment)
                    .add(R.id.fragmentContainer, homeFragment, "home")
                    .commit();
            activeFragment = homeFragment;
            updateActiveTab(0);
        } else {
            if (reportsFragment != null && reportsFragment.isVisible()) activeFragment = reportsFragment;
            else if (alertsFragment != null && alertsFragment.isVisible()) activeFragment = alertsFragment;
            else if (profileFragment != null && profileFragment.isVisible()) activeFragment = profileFragment;
            else activeFragment = homeFragment;
        }

        int startTab = getIntent().getIntExtra("open_tab", -1);
        if (startTab >= 0 && startTab <= 3) {
            openTab(startTab);
        }
    }

    public void openTab(int tabIndex) {
        if (homeFragment == null || reportsFragment == null || alertsFragment == null || profileFragment == null) return;
        if (tabIndex == 0) switchFragment(homeFragment);
        else if (tabIndex == 1) switchFragment(reportsFragment);
        else if (tabIndex == 2) switchFragment(alertsFragment);
        else if (tabIndex == 3) switchFragment(profileFragment);
        updateActiveTab(tabIndex);
    }

    private void setupBottomNavigation() {
        if (navHome != null) navHome.setOnClickListener(v -> openTab(0));
        if (navReports != null) navReports.setOnClickListener(v -> openTab(1));
        if (navNotifications != null) navNotifications.setOnClickListener(v -> openTab(2));
        if (navProfile != null) navProfile.setOnClickListener(v -> openTab(3));

        View.OnClickListener launchReportCapture = v ->
                startActivity(new Intent(CitizenDashboardActivity.this, ReportAccidentActivity.class));
        if (fabCameraReport != null) fabCameraReport.setOnClickListener(launchReportCapture);
        if (navCenterReportSlot != null) navCenterReportSlot.setOnClickListener(launchReportCapture);
    }

    private void switchFragment(Fragment target) {
        if (activeFragment != target) {
            androidx.fragment.app.FragmentTransaction tx = fm.beginTransaction();
            if (activeFragment != null) {
                tx.hide(activeFragment);
            }
            if (target != null) {
                tx.show(target);
            }
            tx.commit();
            activeFragment = target;
        }
    }

    private void updateActiveTab(int tabIndex) {
        styleTabItem(bgHome, ivHome, tvNavHome, tabIndex == 0);
        styleTabItem(bgReports, ivReports, tvNavReports, tabIndex == 1);
        styleTabItem(bgNotifications, ivNotifications, tvNavNotifications, tabIndex == 2);
        styleTabItem(bgProfile, ivProfile, tvNavProfile, tabIndex == 3);

        View headerView = findViewById(R.id.cardDashboardHeader);
        if (headerView != null) {
            headerView.setVisibility(tabIndex == 0 ? View.VISIBLE : View.GONE);
        }

        if (tvUserGreeting != null && tvHeaderSubtitle != null && tabIndex == 0) {
            tvUserGreeting.setText("Hello, " + sessionManager.getUserName());
            tvHeaderSubtitle.setText("Valencia City, Bukidnon • Active Citizen Session");
        }
    }

    private void styleTabItem(FrameLayout bg, ImageView icon, TextView label, boolean active) {
        int activeBg = R.drawable.bg_nav_active_circle;
        int transparentBg = android.R.color.transparent;
        int navyTint = Color.parseColor("#0F2442");
        int inactiveTint = Color.parseColor("#B8C7DC");
        int whiteText = Color.parseColor("#FFFFFF");

        if (bg != null) bg.setBackgroundResource(active ? activeBg : transparentBg);
        if (icon != null) icon.setColorFilter(active ? navyTint : inactiveTint);
        if (label != null) {
            label.setTextColor(active ? whiteText : inactiveTint);
            label.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tvUserGreeting != null) {
            tvUserGreeting.setText("Hello, " + sessionManager.getUserName());
        }
        if (profileFragment != null && profileFragment.isAdded()) {
            profileFragment.refreshProfileTexts();
        }
    }
}
