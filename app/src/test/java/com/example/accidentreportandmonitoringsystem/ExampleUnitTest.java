package com.example.accidentreportandmonitoringsystem;

import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests verifying Valencia City ARMS role/agency configurations and lifecycle status rules
 * against system_architecture_requirements_document-2.md.
 */
public class ExampleUnitTest {

    @Test
    public void verifyAllRequiredResponderAgencyConfigs() {
        assertEquals(4, ResponderAgencyConfig.AgencyType.values().length);

        ResponderAgencyConfig pnp = ResponderAgencyConfig.forAgency(ResponderAgencyConfig.AgencyType.PNP);
        assertEquals("PNP", pnp.agencyCode);
        assertEquals("PNP Dashboard", pnp.dashboardTitle);
        assertEquals(4, pnp.kpis.length);
        assertEquals(6, pnp.menuItems.size());

        ResponderAgencyConfig redCross = ResponderAgencyConfig.forAgency(ResponderAgencyConfig.AgencyType.RED_CROSS);
        assertEquals("RED_CROSS", redCross.agencyCode);
        assertEquals("Red Cross Dashboard", redCross.dashboardTitle);
        assertEquals(4, redCross.kpis.length);
        assertEquals(5, redCross.menuItems.size());

        ResponderAgencyConfig fireStation = ResponderAgencyConfig.forAgency(ResponderAgencyConfig.AgencyType.FIRE_STATION);
        assertEquals("BFP", fireStation.agencyCode);
        assertEquals("Fire Station Dashboard", fireStation.dashboardTitle);
        assertEquals(4, fireStation.kpis.length);
        assertEquals(6, fireStation.menuItems.size());

        ResponderAgencyConfig medicalCenter = ResponderAgencyConfig.forAgency(ResponderAgencyConfig.AgencyType.MEDICAL_CENTER);
        assertEquals("MEDICAL_EMS", medicalCenter.agencyCode);
        assertEquals("Medical Center Dashboard", medicalCenter.dashboardTitle);
        assertEquals(4, medicalCenter.kpis.length);
        assertEquals(6, medicalCenter.menuItems.size());
    }

    @Test
    public void verifyStatusAndReferralRoutingLogic() {
        ResponderAgencyConfig redCross = ResponderAgencyConfig.forAgency(ResponderAgencyConfig.AgencyType.RED_CROSS);
        ResponderAgencyConfig medicalCenter = ResponderAgencyConfig.forAgency(ResponderAgencyConfig.AgencyType.MEDICAL_CENTER);

        assertEquals("PENDING", ResponderAgencyConfig.normalizeStatus(null));
        assertEquals("VERIFIED", ResponderAgencyConfig.normalizeStatus("verified"));

        // A REFERRED case is handed off (inactive) for Red Cross, but active incoming for Valencia Medical Center
        assertFalse(redCross.isActiveStatus("REFERRED"));
        assertTrue(medicalCenter.isActiveStatus("REFERRED"));

        // RESOLVED / COMPLETED are completed for all agencies
        assertTrue(redCross.isCompletedStatus("COMPLETED"));
        assertTrue(medicalCenter.isCompletedStatus("RESOLVED"));
    }

    @Test
    public void verifyNetworkingAndFormattingHelpers() {
        assertEquals("Road Accident", ResponderAgencyConfig.formatIncidentType("ROAD_ACCIDENT"));
        assertEquals("Medical Emergency", ResponderAgencyConfig.formatIncidentType("MEDICAL_EMERGENCY"));
        assertEquals("ACTION_TEAM_MEMBERS", ResponderAgencyConfig.ACTION_TEAM_MEMBERS);
        assertNotNull(com.example.accidentreportandmonitoringsystem.network.RetrofitClient.getOkHttpClient());
        assertNotNull(com.example.accidentreportandmonitoringsystem.network.RetrofitClient.getService(null));
        assertTrue(com.example.accidentreportandmonitoringsystem.remote.ApiClient.jsonToFormMap(null).isEmpty());
    }
}
