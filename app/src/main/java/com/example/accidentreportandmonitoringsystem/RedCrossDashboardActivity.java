package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;

/**
 * Dedicated dashboard for Philippine Red Cross – Emergency Medical Responders
 */
public class RedCrossDashboardActivity extends ResponderDashboardActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setContentView(R.layout.activity_red_cross_dashboard);
        super.onCreate(savedInstanceState);
    }
}
