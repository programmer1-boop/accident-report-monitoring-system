package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.fragments.ResponderAlertsFragment;

public class ResponderAlertsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_responder_alerts);

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.responderAlertsActivityContainer, ResponderAlertsFragment.newInstance(true))
                    .commit();
        }
    }
}
