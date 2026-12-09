package com.example.accidentreportandmonitoringsystem.remote;

import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.example.accidentreportandmonitoringsystem.utils.ResponderMemberAssignmentHelper;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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

    @Test
    public void extractFirstImageUrlReadsImageUrlsArrayAndPhotoUrlFallback() throws Exception {
        JSONObject withArray = new JSONObject()
                .put("image_urls", new JSONArray().put("/uploads/ARMS_101.jpg"));
        JSONObject withSingle = new JSONObject()
                .put("photo_url", "/uploads/ARMS_102.jpg");

        assertEquals("/uploads/ARMS_101.jpg", ResponderAgencyConfig.extractFirstImageUrl(withArray));
        assertEquals("/uploads/ARMS_102.jpg", ResponderAgencyConfig.extractFirstImageUrl(withSingle));
        assertEquals("", ResponderAgencyConfig.extractFirstImageUrl(new JSONObject()));
    }

    @Test
    public void globalUserStoreUpsertsAndUpdatesAccountStatus() throws Exception {
        ValenciaGlobalUserStore.clearAll();
        ValenciaGlobalUserStore.addUser(new JSONObject()
                .put("email", "officer@arms.gov.ph")
                .put("name", "Officer One")
                .put("status", "Active"));

        ValenciaGlobalUserStore.updateUserStatus("Officer@arms.gov.ph", "Deactivated");
        JSONArray users = ValenciaGlobalUserStore.getUsers();

        assertEquals(1, users.length());
        assertEquals("Deactivated", users.getJSONObject(0).getString("status"));
        assertEquals("DEACTIVATED", users.getJSONObject(0).getString("account_status"));

        ValenciaGlobalUserStore.removeUser("officer@arms.gov.ph");
        assertEquals(0, ValenciaGlobalUserStore.getUsers().length());
    }

    @Test
    public void responderMemberSeesOnlyReportsAssignedToThatMember() throws Exception {
        JSONObject unassignedAgencyReport = new JSONObject()
                .put("incident_reference", "RPT-10001")
                .put("assigned_responders", "PNP");

        assertFalse(ResponderMemberAssignmentHelper.isAssignedToMemberIdentity(
                unassignedAgencyReport,
                null,
                "PNP",
                "member-1",
                "pnp.member1@arms.gov.ph",
                "Patrolman Marco Reyes"
        ));

        JSONObject multiAgencyAssignedToMember1 = new JSONObject()
                .put("incident_reference", "RPT-10002")
                .put("assigned_member_id", "member-1")
                .put("assigned_member_email", "pnp.member1@arms.gov.ph")
                .put("assigned_members_by_agency", new JSONObject()
                        .put("PNP", new JSONObject()
                                .put("id", "member-1")
                                .put("email", "pnp.member1@arms.gov.ph")
                                .put("name", "Patrolman Marco Reyes")));

        assertTrue(ResponderMemberAssignmentHelper.isAssignedToMemberIdentity(
                multiAgencyAssignedToMember1,
                null,
                "PNP",
                "member-1",
                "pnp.member1@arms.gov.ph",
                "Patrolman Marco Reyes"
        ));
        assertFalse(ResponderMemberAssignmentHelper.isAssignedToMemberIdentity(
                multiAgencyAssignedToMember1,
                null,
                "PNP",
                "member-2",
                "pnp.member2@arms.gov.ph",
                "Patrolman Second"
        ));
        assertFalse(ResponderMemberAssignmentHelper.isAssignedToMemberIdentity(
                multiAgencyAssignedToMember1,
                null,
                "RED_CROSS",
                "rc-member-1",
                "redcross.member@arms.gov.ph",
                "EMT Sofia Cruz"
        ));
    }
}
