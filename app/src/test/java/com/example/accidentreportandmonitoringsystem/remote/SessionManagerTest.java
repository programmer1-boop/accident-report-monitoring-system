package com.example.accidentreportandmonitoringsystem.remote;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SessionManagerTest {

    @Test
    public void localReportHistoryIncludesOnlyCurrentCitizenReports() throws Exception {
        JSONArray reports = new JSONArray()
                .put(new JSONObject().put("incident_reference", "OWN-1").put("reporter_email", "citizen@example.com"))
                .put(new JSONObject().put("incident_reference", "OTHER-1").put("reporter_email", "other@example.com"))
                .put(new JSONObject().put("incident_reference", "LEGACY-1"));

        JSONArray ownedReports = SessionManager.filterReportsByReporterEmail(reports, "Citizen@Example.com");

        assertEquals(1, ownedReports.length());
        assertEquals("OWN-1", ownedReports.getJSONObject(0).getString("incident_reference"));
    }

    @Test
    public void localReportHistoryIsEmptyWithoutCurrentCitizenIdentity() throws Exception {
        JSONArray reports = new JSONArray()
                .put(new JSONObject().put("reporter_email", "citizen@example.com"));

        assertEquals(0, SessionManager.filterReportsByReporterEmail(reports, "").length());
    }
}
