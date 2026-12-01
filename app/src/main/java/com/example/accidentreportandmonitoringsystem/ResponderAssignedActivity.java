package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.fragments.ResponderAssignedFragment;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;

public class ResponderAssignedActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_responder_assigned);

        if (savedInstanceState == null) {
            String filter = getIntent().getStringExtra(ResponderAssignedFragment.ARG_FILTER);
            String title = getIntent().getStringExtra(ResponderAssignedFragment.ARG_TITLE);
            if (filter == null) filter = ResponderAgencyConfig.FILTER_ALL;

            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.responderAssignedActivityContainer,
                            ResponderAssignedFragment.newInstance(filter, title, true))
                    .commit();
        }
    }
}
