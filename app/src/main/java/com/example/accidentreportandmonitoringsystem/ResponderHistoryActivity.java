package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.fragments.ResponderHistoryFragment;

public class ResponderHistoryActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_responder_history);

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.responderHistoryActivityContainer, ResponderHistoryFragment.newInstance(true))
                    .commit();
        }
    }
}
