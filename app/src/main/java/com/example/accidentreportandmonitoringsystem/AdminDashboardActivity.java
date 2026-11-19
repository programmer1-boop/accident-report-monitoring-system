package com.example.accidentreportandmonitoringsystem;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import com.example.accidentreportandmonitoringsystem.fragments.AdminActivityFragment;
import com.example.accidentreportandmonitoringsystem.fragments.AdminHomeFragment;
import com.example.accidentreportandmonitoringsystem.fragments.AdminProfileFragment;
import com.example.accidentreportandmonitoringsystem.fragments.AdminTeamsFragment;
import com.example.accidentreportandmonitoringsystem.fragments.AdminUsersFragment;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;

public class AdminDashboardActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private final Fragment homeFragment = new AdminHomeFragment();
    private final Fragment usersFragment = new AdminUsersFragment();
    private final Fragment teamsFragment = new AdminTeamsFragment();
    private final Fragment activityFragment = new AdminActivityFragment();
    private final Fragment profileFragment = new AdminProfileFragment();
    private final FragmentManager fm = getSupportFragmentManager();
    private Fragment activeFragment;

    private LinearLayout navAdminHome, navAdminUsers, navAdminTeams, navAdminActivity, navAdminProfile;
    private FrameLayout bgAdminHome, bgAdminUsers, bgAdminTeams, bgAdminActivity, bgAdminProfile;
    private ImageView ivAdminHome, ivAdminUsers, ivAdminTeams, ivAdminActivity, ivAdminProfile;
    private TextView tvAdminHome, tvAdminUsers, tvAdminTeams, tvAdminActivity, tvAdminProfile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.parseColor("#F8FAFC")));
        setContentView(R.layout.activity_admin_dashboard);

        sessionManager = new SessionManager(this);

        navAdminHome = findViewById(R.id.navAdminHome);
        navAdminUsers = findViewById(R.id.navAdminUsers);
        navAdminTeams = findViewById(R.id.navAdminTeams);
        navAdminActivity = findViewById(R.id.navAdminActivity);
        navAdminProfile = findViewById(R.id.navAdminProfile);

        bgAdminHome = findViewById(R.id.bgAdminHome);
        bgAdminUsers = findViewById(R.id.bgAdminUsers);
        bgAdminTeams = findViewById(R.id.bgAdminTeams);
        bgAdminActivity = findViewById(R.id.bgAdminActivity);
        bgAdminProfile = findViewById(R.id.bgAdminProfile);

        ivAdminHome = findViewById(R.id.ivAdminHome);
        ivAdminUsers = findViewById(R.id.ivAdminUsers);
        ivAdminTeams = findViewById(R.id.ivAdminTeams);
        ivAdminActivity = findViewById(R.id.ivAdminActivity);
        ivAdminProfile = findViewById(R.id.ivAdminProfile);

        tvAdminHome = findViewById(R.id.tvAdminHome);
        tvAdminUsers = findViewById(R.id.tvAdminUsers);
        tvAdminTeams = findViewById(R.id.tvAdminTeams);
        tvAdminActivity = findViewById(R.id.tvAdminActivity);
        tvAdminProfile = findViewById(R.id.tvAdminProfile);

        if (savedInstanceState == null) {
            try {
                fm.beginTransaction().add(R.id.adminFragmentContainer, profileFragment, "profile").hide(profileFragment).commit();
                fm.beginTransaction().add(R.id.adminFragmentContainer, activityFragment, "activity").hide(activityFragment).commit();
                fm.beginTransaction().add(R.id.adminFragmentContainer, teamsFragment, "teams").hide(teamsFragment).commit();
                fm.beginTransaction().add(R.id.adminFragmentContainer, usersFragment, "users").hide(usersFragment).commit();
                fm.beginTransaction().add(R.id.adminFragmentContainer, homeFragment, "home").commit();
                activeFragment = homeFragment;
                updateNavSelection(0);
            } catch (Exception e) {
                Toast.makeText(this, "Error loading admin dashboard: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }

        if (navAdminHome != null) navAdminHome.setOnClickListener(v -> selectTab(0, homeFragment));
        if (navAdminUsers != null) navAdminUsers.setOnClickListener(v -> selectTab(1, usersFragment));
        if (navAdminTeams != null) navAdminTeams.setOnClickListener(v -> selectTab(2, teamsFragment));
        if (navAdminActivity != null) navAdminActivity.setOnClickListener(v -> selectTab(3, activityFragment));
        if (navAdminProfile != null) navAdminProfile.setOnClickListener(v -> selectTab(4, profileFragment));
    }

    public void switchToTab(int index) {
        Fragment[] frags = {homeFragment, usersFragment, teamsFragment, activityFragment, profileFragment};
        if (index >= 0 && index < frags.length) {
            selectTab(index, frags[index]);
        }
    }

    private void selectTab(int index, Fragment target) {
        if (activeFragment != target && target != null) {
            try {
                fm.beginTransaction().hide(activeFragment).show(target).commit();
                activeFragment = target;
                updateNavSelection(index);
            } catch (Exception e) {
                Toast.makeText(this, "Navigation error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void updateNavSelection(int index) {
        FrameLayout[] bgs = {bgAdminHome, bgAdminUsers, bgAdminTeams, bgAdminActivity, bgAdminProfile};
        ImageView[] ivs = {ivAdminHome, ivAdminUsers, ivAdminTeams, ivAdminActivity, ivAdminProfile};
        TextView[] tvs = {tvAdminHome, tvAdminUsers, tvAdminTeams, tvAdminActivity, tvAdminProfile};

        int navy = Color.parseColor("#142B4A");
        int white = Color.parseColor("#FFFFFF");
        int trans = Color.TRANSPARENT;

        for (int i = 0; i < 5; i++) {
            if (bgs[i] != null) bgs[i].setBackgroundResource(i == index ? R.drawable.bg_nav_active_circle : trans);
            if (ivs[i] != null) ivs[i].setColorFilter(i == index ? navy : white);
            if (tvs[i] != null) {
                tvs[i].setTextColor(white);
                tvs[i].setTypeface(null, i == index ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            }
        }
    }
}
