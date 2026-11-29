package com.example.accidentreportandmonitoringsystem.utils;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import com.example.accidentreportandmonitoringsystem.BfpDashboardActivity;
import com.example.accidentreportandmonitoringsystem.CdrrmoDashboardActivity;
import com.example.accidentreportandmonitoringsystem.MedicalDashboardActivity;
import com.example.accidentreportandmonitoringsystem.PnpDashboardActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.RedCrossDashboardActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Centralized agency UI/UX configuration for Emergency Responders strictly aligned with
 * system_architecture_requirements_document-2.md (Sections 6, 7, 8, 9, 14, 15, and 20).
 */
public class ResponderAgencyConfig {

    public enum AgencyType {
        PNP,
        RED_CROSS,
        FIRE_STATION,
        MEDICAL_CENTER,
        CDRRMO
    }

    public static final String FILTER_ALL = "ALL";
    public static final String FILTER_NEW = "NEW";
    public static final String FILTER_PENDING = "PENDING";
    public static final String FILTER_ASSIGNED = "ASSIGNED";
    public static final String FILTER_INVESTIGATION = "INVESTIGATION";
    public static final String FILTER_RESPONDING = "RESPONDING";
    public static final String FILTER_ACTIVE = "ACTIVE";
    public static final String FILTER_FIRE = "FIRE";
    public static final String FILTER_INCOMING = "INCOMING";
    public static final String FILTER_MEDICAL_ALERTS = "MEDICAL_ALERTS";
    public static final String FILTER_REFERRED = "REFERRED";
    public static final String FILTER_COMPLETED = "COMPLETED";

    public static final String ACTION_MAP = "ACTION_MAP";
    public static final String ACTION_HISTORY = "ACTION_HISTORY";
    public static final String ACTION_ALERTS = "ACTION_ALERTS";

    public static class KpiItem {
        public final String label;
        public final String filterKey;
        public final int bgColor;
        public final int strokeColor;
        public final int accentColor;
        @DrawableRes public final int iconRes;

        public KpiItem(String label, String filterKey, int bgColor, int strokeColor, int accentColor, @DrawableRes int iconRes) {
            this.label = label;
            this.filterKey = filterKey;
            this.bgColor = bgColor;
            this.strokeColor = strokeColor;
            this.accentColor = accentColor;
            this.iconRes = iconRes;
        }
    }

    public static class MenuItemConfig {
        public final String title;
        public final String subtitle;
        public final String actionOrFilter;
        @DrawableRes public final int iconRes;
        public final int iconBgColor;
        public final int iconTintColor;

        public MenuItemConfig(String title, String subtitle, String actionOrFilter, @DrawableRes int iconRes, int iconBgColor, int iconTintColor) {
            this.title = title;
            this.subtitle = subtitle;
            this.actionOrFilter = actionOrFilter;
            this.iconRes = iconRes;
            this.iconBgColor = iconBgColor;
            this.iconTintColor = iconTintColor;
        }
    }

    public static class FilterTab {
        public final String label;
        public final String filterKey;

        public FilterTab(String label, String filterKey) {
            this.label = label;
            this.filterKey = filterKey;
        }
    }

    public final AgencyType agencyType;
    public final String agencyCode;
    public final String dashboardTitle;
    public final String fullAgencyName;
    public final String roleTagline;
    public final String roleBadgeText;
    public final String stationName;
    public final String stationAddress;
    public final String hotlineDisplay;
    public final String hotlineTel;
    public final double stationLat;
    public final double stationLng;

    public final int primaryColor;
    public final int accentColor;
    public final int softSurfaceColor;
    public final int softBorderColor;

    public final String casesScreenTitle;
    public final String historyScreenTitle;
    public final String alertsScreenTitle;
    public final String detailScreenTitle;
    public final String primaryCardActionLabel;
    public final String notesSectionTitle;
    public final String notesHint;
    public final String step1Label;
    public final String step2Label;
    public final String step3Label;
    public final String step4Label;
    public final String[] checklistItems;
    public final KpiItem[] kpis;
    public final List<MenuItemConfig> menuItems;
    public final List<FilterTab> filterTabs;

    private ResponderAgencyConfig(
            AgencyType agencyType,
            String agencyCode,
            String dashboardTitle,
            String fullAgencyName,
            String roleTagline,
            String roleBadgeText,
            String stationName,
            String stationAddress,
            String hotlineDisplay,
            String hotlineTel,
            double stationLat,
            double stationLng,
            int primaryColor,
            int accentColor,
            int softSurfaceColor,
            int softBorderColor,
            String casesScreenTitle,
            String historyScreenTitle,
            String alertsScreenTitle,
            String detailScreenTitle,
            String primaryCardActionLabel,
            String notesSectionTitle,
            String notesHint,
            String step1Label,
            String step2Label,
            String step3Label,
            String step4Label,
            String[] checklistItems,
            KpiItem[] kpis,
            List<MenuItemConfig> menuItems,
            List<FilterTab> filterTabs
    ) {
        this.agencyType = agencyType;
        this.agencyCode = agencyCode;
        this.dashboardTitle = dashboardTitle;
        this.fullAgencyName = fullAgencyName;
        this.roleTagline = roleTagline;
        this.roleBadgeText = roleBadgeText;
        this.stationName = stationName;
        this.stationAddress = stationAddress;
        this.hotlineDisplay = hotlineDisplay;
        this.hotlineTel = hotlineTel;
        this.stationLat = stationLat;
        this.stationLng = stationLng;
        this.primaryColor = primaryColor;
        this.accentColor = accentColor;
        this.softSurfaceColor = softSurfaceColor;
        this.softBorderColor = softBorderColor;
        this.casesScreenTitle = casesScreenTitle;
        this.historyScreenTitle = historyScreenTitle;
        this.alertsScreenTitle = alertsScreenTitle;
        this.detailScreenTitle = detailScreenTitle;
        this.primaryCardActionLabel = primaryCardActionLabel;
        this.notesSectionTitle = notesSectionTitle;
        this.notesHint = notesHint;
        this.step1Label = step1Label;
        this.step2Label = step2Label;
        this.step3Label = step3Label;
        this.step4Label = step4Label;
        this.checklistItems = checklistItems;
        this.kpis = kpis;
        this.menuItems = menuItems;
        this.filterTabs = filterTabs;
    }

    public static ResponderAgencyConfig resolve(Context context) {
        SessionManager sm = new SessionManager(context);
        String raw = sm.getUserAgency();
        String upper = raw != null ? raw.trim().toUpperCase(Locale.ROOT) : "";

        if (context instanceof PnpDashboardActivity || upper.contains("PNP") || upper.contains("POLICE")) {
            return forAgency(AgencyType.PNP);
        }
        if (context instanceof RedCrossDashboardActivity || upper.contains("RED_CROSS") || upper.contains("REDCROSS") || upper.contains("RED CROSS")) {
            return forAgency(AgencyType.RED_CROSS);
        }
        if (context instanceof BfpDashboardActivity || upper.contains("BFP") || upper.contains("FIRE")) {
            return forAgency(AgencyType.FIRE_STATION);
        }
        if (context instanceof MedicalDashboardActivity || upper.contains("MED") || upper.contains("HEMS") || upper.contains("HOSPITAL")) {
            return forAgency(AgencyType.MEDICAL_CENTER);
        }
        if (context instanceof CdrrmoDashboardActivity || upper.contains("CDRRMO")) {
            return forAgency(AgencyType.CDRRMO);
        }
        return forAgency(AgencyType.RED_CROSS);
    }

    public static ResponderAgencyConfig forAgency(AgencyType type) {
        switch (type) {
            case PNP: {
                KpiItem[] kpis = new KpiItem[]{
                        new KpiItem("New Incidents", FILTER_NEW, Color.parseColor("#FFFBEB"), Color.parseColor("#FDE68A"), Color.parseColor("#B45309"), R.drawable.ic_alert),
                        new KpiItem("Assigned Cases", FILTER_ASSIGNED, Color.parseColor("#EFF6FF"), Color.parseColor("#BFDBFE"), Color.parseColor("#1D4ED8"), R.drawable.ic_responder_clipboard),
                        new KpiItem("Under Investigation", FILTER_INVESTIGATION, Color.parseColor("#EEF2FF"), Color.parseColor("#C7D2FE"), Color.parseColor("#4338CA"), R.drawable.ic_shield),
                        new KpiItem("Completed Cases", FILTER_COMPLETED, Color.parseColor("#ECFDF5"), Color.parseColor("#A7F3D0"), Color.parseColor("#16865C"), R.drawable.ic_responder_check)
                };
                List<MenuItemConfig> menu = new ArrayList<>();
                menu.add(new MenuItemConfig("Accident Reports", "Review & verify reported road incidents", FILTER_ALL, R.drawable.ic_reports, Color.parseColor("#EFF6FF"), Color.parseColor("#1E3A8A")));
                menu.add(new MenuItemConfig("Assigned Incidents", "Accept & manage cases assigned to PNP", FILTER_ASSIGNED, R.drawable.ic_responder_clipboard, Color.parseColor("#DBEAFE"), Color.parseColor("#1D4ED8")));
                menu.add(new MenuItemConfig("Investigation", "Conduct investigations & append case notes", FILTER_INVESTIGATION, R.drawable.ic_shield, Color.parseColor("#EEF2FF"), Color.parseColor("#4338CA")));
                menu.add(new MenuItemConfig("Accident Map", "Live Valencia City incident pins & GPS routes", ACTION_MAP, R.drawable.ic_responder_map, Color.parseColor("#E0F2FE"), Color.parseColor("#0369A1")));
                menu.add(new MenuItemConfig("Incident History", "Completed law enforcement incident archive", ACTION_HISTORY, R.drawable.ic_responder_history, Color.parseColor("#ECFDF5"), Color.parseColor("#16865C")));
                menu.add(new MenuItemConfig("Notifications", "Dispatch alerts & incident status updates", ACTION_ALERTS, R.drawable.ic_bell, Color.parseColor("#FEF2F2"), Color.parseColor("#DC2626")));

                List<FilterTab> tabs = new ArrayList<>();
                tabs.add(new FilterTab("All Reports", FILTER_ALL));
                tabs.add(new FilterTab("New", FILTER_NEW));
                tabs.add(new FilterTab("Assigned", FILTER_ASSIGNED));
                tabs.add(new FilterTab("Investigating", FILTER_INVESTIGATION));

                return new ResponderAgencyConfig(
                        AgencyType.PNP,
                        "PNP",
                        "PNP Dashboard",
                        "Philippine National Police (PNP)",
                        "Law Enforcement, Verification & Investigation",
                        "LAW ENFORCEMENT",
                        "PNP Valencia City Police Station",
                        "Barangay Poblacion East, Valencia City, Bukidnon",
                        "(088) 828-1221",
                        "tel:0888281221",
                        7.9048,
                        125.0978,
                        Color.parseColor("#1E3A8A"),
                        Color.parseColor("#1D4ED8"),
                        Color.parseColor("#EFF6FF"),
                        Color.parseColor("#BFDBFE"),
                        "PNP Accident Reports",
                        "Incident History",
                        "PNP Notifications",
                        "PNP Case & Investigation",
                        "Investigate",
                        "Police Investigation Notes",
                        "Enter scene findings, witness details, or traffic report notes...",
                        "1. Accept Assigned Incident",
                        "2. En Route / Responding",
                        "3. On Scene (Investigating)",
                        "4. Complete Case Investigation",
                        new String[]{
                                "Scene perimeter & traffic safety secured",
                                "Driver licenses & vehicle details verified",
                                "Photographic evidence & witness statements logged",
                                "Police blotter / investigation report filed"
                        },
                        kpis,
                        menu,
                        tabs
                );
            }

            case FIRE_STATION: {
                KpiItem[] kpis = new KpiItem[]{
                        new KpiItem("Rescue Requests", FILTER_PENDING, Color.parseColor("#FFF7ED"), Color.parseColor("#FED7AA"), Color.parseColor("#C2410C"), R.drawable.ic_alert),
                        new KpiItem("Active Operations", FILTER_ACTIVE, Color.parseColor("#FFFBEB"), Color.parseColor("#FDE68A"), Color.parseColor("#B45309"), R.drawable.ic_shield),
                        new KpiItem("Fire Incidents", FILTER_FIRE, Color.parseColor("#FEF2F2"), Color.parseColor("#FECACA"), Color.parseColor("#DC2626"), R.drawable.ic_responder_fire),
                        new KpiItem("Completed Cases", FILTER_COMPLETED, Color.parseColor("#ECFDF5"), Color.parseColor("#A7F3D0"), Color.parseColor("#16865C"), R.drawable.ic_responder_check)
                };
                List<MenuItemConfig> menu = new ArrayList<>();
                menu.add(new MenuItemConfig("Rescue Requests", "Vehicle extraction & emergency rescue alerts", FILTER_PENDING, R.drawable.ic_responder_clipboard, Color.parseColor("#FFF7ED"), Color.parseColor("#C2410C")));
                menu.add(new MenuItemConfig("Active Operations", "Ongoing rescue dispatch & hazard mitigation", FILTER_ACTIVE, R.drawable.ic_shield, Color.parseColor("#FFFBEB"), Color.parseColor("#B45309")));
                menu.add(new MenuItemConfig("Fire Incidents", "Fire-related road accidents & fuel hazards", FILTER_FIRE, R.drawable.ic_responder_fire, Color.parseColor("#FEF2F2"), Color.parseColor("#DC2626")));
                menu.add(new MenuItemConfig("Accident Map", "Live GPS coordinates & fire truck routing", ACTION_MAP, R.drawable.ic_responder_map, Color.parseColor("#E0F2FE"), Color.parseColor("#0369A1")));
                menu.add(new MenuItemConfig("Response History", "Completed fire & rescue operational logs", ACTION_HISTORY, R.drawable.ic_responder_history, Color.parseColor("#ECFDF5"), Color.parseColor("#16865C")));
                menu.add(new MenuItemConfig("Notifications", "Rescue dispatch alerts & status updates", ACTION_ALERTS, R.drawable.ic_bell, Color.parseColor("#FEF2F2"), Color.parseColor("#DC2626")));

                List<FilterTab> tabs = new ArrayList<>();
                tabs.add(new FilterTab("All Rescue", FILTER_ALL));
                tabs.add(new FilterTab("Rescue Requests", FILTER_PENDING));
                tabs.add(new FilterTab("Active Ops", FILTER_ACTIVE));
                tabs.add(new FilterTab("Fire Incidents", FILTER_FIRE));

                return new ResponderAgencyConfig(
                        AgencyType.FIRE_STATION,
                        "BFP",
                        "Fire Station Dashboard",
                        "Valencia City Fire Station (BFP)",
                        "Vehicle Extraction, Rescue & Fire Hazard Mitigation",
                        "FIRE & RESCUE",
                        "BFP Valencia City Fire Station",
                        "Sayre Highway North, Valencia City, Bukidnon",
                        "(088) 828-1119",
                        "tel:0888281119",
                        7.9118,
                        125.0926,
                        Color.parseColor("#C2410C"),
                        Color.parseColor("#EA580C"),
                        Color.parseColor("#FFF7ED"),
                        Color.parseColor("#FED7AA"),
                        "Rescue & Fire Requests",
                        "Response History",
                        "Fire Station Notifications",
                        "Fire & Rescue Operations",
                        "Rescue Ops",
                        "Rescue & Hazard Clearance Log",
                        "Record vehicle extraction actions, fire containment, or hazard clearance...",
                        "1. Accept Rescue Operation",
                        "2. Dispatch Team / Responding",
                        "3. On Scene (Rescue / Mitigation)",
                        "4. Complete & Clear Site",
                        new String[]{
                                "Vehicle extraction & victim rescue completed",
                                "Fire / fuel spill / electrical hazard contained",
                                "Roadway debris cleared & perimeter safe",
                                "Site handed over to PNP / Traffic control"
                        },
                        kpis,
                        menu,
                        tabs
                );
            }

            case MEDICAL_CENTER: {
                KpiItem[] kpis = new KpiItem[]{
                        new KpiItem("Incoming Cases", FILTER_INCOMING, Color.parseColor("#F0FDFA"), Color.parseColor("#99F6E4"), Color.parseColor("#0F766E"), R.drawable.ic_responder_refer),
                        new KpiItem("Medical Alerts", FILTER_MEDICAL_ALERTS, Color.parseColor("#FEF2F2"), Color.parseColor("#FECACA"), Color.parseColor("#DC2626"), R.drawable.ic_alert),
                        new KpiItem("Active Cases", FILTER_ACTIVE, Color.parseColor("#EFF6FF"), Color.parseColor("#BFDBFE"), Color.parseColor("#1D4ED8"), R.drawable.ic_responder_medical),
                        new KpiItem("Completed Cases", FILTER_COMPLETED, Color.parseColor("#ECFDF5"), Color.parseColor("#A7F3D0"), Color.parseColor("#16865C"), R.drawable.ic_responder_check)
                };
                List<MenuItemConfig> menu = new ArrayList<>();
                menu.add(new MenuItemConfig("Incoming Cases", "Red Cross referrals & incoming ER casualties", FILTER_INCOMING, R.drawable.ic_responder_refer, Color.parseColor("#F0FDFA"), Color.parseColor("#0F766E")));
                menu.add(new MenuItemConfig("Medical Alerts", "Severe casualty & trauma field updates", FILTER_MEDICAL_ALERTS, R.drawable.ic_alert, Color.parseColor("#FEF2F2"), Color.parseColor("#DC2626")));
                menu.add(new MenuItemConfig("Active Cases", "ER preparation & active patient intake", FILTER_ACTIVE, R.drawable.ic_responder_medical, Color.parseColor("#ECFDF5"), Color.parseColor("#047857")));
                menu.add(new MenuItemConfig("Accident Map", "Incident sites & incoming ambulance coordinates", ACTION_MAP, R.drawable.ic_responder_map, Color.parseColor("#E0F2FE"), Color.parseColor("#0369A1")));
                menu.add(new MenuItemConfig("Case History", "Completed hospital intake & coordination logs", ACTION_HISTORY, R.drawable.ic_responder_history, Color.parseColor("#ECFDF5"), Color.parseColor("#16865C")));
                menu.add(new MenuItemConfig("Notifications", "Hospital alerts & field referral notices", ACTION_ALERTS, R.drawable.ic_bell, Color.parseColor("#FFFBEB"), Color.parseColor("#B45309")));

                List<FilterTab> tabs = new ArrayList<>();
                tabs.add(new FilterTab("All Cases", FILTER_ALL));
                tabs.add(new FilterTab("Incoming", FILTER_INCOMING));
                tabs.add(new FilterTab("Medical Alerts", FILTER_MEDICAL_ALERTS));
                tabs.add(new FilterTab("Active Intake", FILTER_ACTIVE));

                return new ResponderAgencyConfig(
                        AgencyType.MEDICAL_CENTER,
                        "MEDICAL_EMS",
                        "Medical Center Dashboard",
                        "Valencia Medical Center",
                        "Casualty Processing & Emergency Room Coordination",
                        "MEDICAL CENTER • ER",
                        "Valencia Medical Center Emergency Dept.",
                        "Bagontaas Highway, Valencia City, Bukidnon",
                        "(088) 828-5555",
                        "tel:0888285555",
                        7.9162,
                        125.0904,
                        Color.parseColor("#047857"),
                        Color.parseColor("#059669"),
                        Color.parseColor("#ECFDF5"),
                        Color.parseColor("#A7F3D0"),
                        "Incoming Medical Cases",
                        "Case History",
                        "Medical Center Notifications",
                        "Medical Center Case Intake",
                        "Manage Intake",
                        "Hospital Coordination & ER Intake Notes",
                        "Log trauma readiness, triage level, ER bay assignment, or patient intake notes...",
                        "1. Acknowledge Incoming Case",
                        "2. Preparing ER / Coordinating",
                        "3. Patient Admitted (On Intake)",
                        "4. Complete Medical Case",
                        new String[]{
                                "Emergency Room / Trauma bay prepared",
                                "Attending physician & nursing team alerted",
                                "Ambulance handoff & casualty count confirmed",
                                "Patient intake & medical record documented"
                        },
                        kpis,
                        menu,
                        tabs
                );
            }

            case CDRRMO: {
                KpiItem[] kpis = new KpiItem[]{
                        new KpiItem("Emergency Reports", FILTER_ALL, Color.parseColor("#FEF2F2"), Color.parseColor("#FECACA"), Color.parseColor("#B91C1C"), R.drawable.ic_alert),
                        new KpiItem("Pending Response", FILTER_PENDING, Color.parseColor("#FFFBEB"), Color.parseColor("#FDE68A"), Color.parseColor("#B45309"), R.drawable.ic_responder_clipboard),
                        new KpiItem("Responding", FILTER_RESPONDING, Color.parseColor("#EFF6FF"), Color.parseColor("#BFDBFE"), Color.parseColor("#1D4ED8"), R.drawable.ic_responder_medical),
                        new KpiItem("Completed", FILTER_COMPLETED, Color.parseColor("#ECFDF5"), Color.parseColor("#A7F3D0"), Color.parseColor("#16865C"), R.drawable.ic_responder_check)
                };
                List<MenuItemConfig> menu = new ArrayList<>();
                menu.add(new MenuItemConfig("Emergency Reports", "Casualty metrics & urgent medical/rescue alerts", FILTER_ALL, R.drawable.ic_reports, Color.parseColor("#FFF7ED"), Color.parseColor("#9A3412")));
                menu.add(new MenuItemConfig("Active Responses", "Field emergency care & hospital referrals", FILTER_RESPONDING, R.drawable.ic_responder_medical, Color.parseColor("#EFF6FF"), Color.parseColor("#1D4ED8")));
                menu.add(new MenuItemConfig("Accident Map", "Live GPS navigation to incident coordinates", ACTION_MAP, R.drawable.ic_responder_map, Color.parseColor("#E0F2FE"), Color.parseColor("#0369A1")));
                menu.add(new MenuItemConfig("Response History", "Completed & referred response records", ACTION_HISTORY, R.drawable.ic_responder_history, Color.parseColor("#ECFDF5"), Color.parseColor("#16865C")));
                menu.add(new MenuItemConfig("Notifications", "Real-time dispatch & emergency alerts", ACTION_ALERTS, R.drawable.ic_bell, Color.parseColor("#FEF2F2"), Color.parseColor("#DC2626")));

                List<FilterTab> tabs = new ArrayList<>();
                tabs.add(new FilterTab("All Emergency", FILTER_ALL));
                tabs.add(new FilterTab("Pending", FILTER_PENDING));
                tabs.add(new FilterTab("Responding", FILTER_RESPONDING));
                tabs.add(new FilterTab("Referred", FILTER_REFERRED));

                return new ResponderAgencyConfig(
                        AgencyType.CDRRMO,
                        "CDRRMO",
                        "Emergency Medical & Rescue",
                        "CDRRMO • Emergency Medical & Rescue",
                        "Emergency Medical Triage, Rescue & Hospital Coordination",
                        "EMERGENCY MEDICAL & RESCUE",
                        "Valencia City CDRRMO Operations Center",
                        "Sayre Highway South, Valencia City, Bukidnon",
                        "(088) 828-1234",
                        "tel:0888281234",
                        7.9018,
                        125.0912,
                        Color.parseColor("#9A3412"),
                        Color.parseColor("#D97706"),
                        Color.parseColor("#FFFBEB"),
                        Color.parseColor("#FDE68A"),
                        "Emergency Medical Reports",
                        "Response History",
                        "Emergency Alerts",
                        "Emergency Medical Response",
                        "Manage Response",
                        "Field Medical & Rescue Assistance Notes",
                        "Record patient vitals, first aid administered, triage level, or rescue actions...",
                        "1. Accept Emergency Request",
                        "2. Responding / En Route",
                        "3. On Scene (Field Care)",
                        "4. Complete Field Response",
                        new String[]{
                                "Casualties triaged & vital signs assessed",
                                "Emergency first aid / stabilization applied",
                                "Stretcher / ambulance transport prepared",
                                "Receiving hospital notified if referral needed"
                        },
                        kpis,
                        menu,
                        tabs
                );
            }

            case RED_CROSS:
            default: {
                KpiItem[] kpis = new KpiItem[]{
                        new KpiItem("Emergency Reports", FILTER_ALL, Color.parseColor("#FEF2F2"), Color.parseColor("#FECACA"), Color.parseColor("#B91C1C"), R.drawable.ic_alert),
                        new KpiItem("Pending Response", FILTER_PENDING, Color.parseColor("#FFFBEB"), Color.parseColor("#FDE68A"), Color.parseColor("#B45309"), R.drawable.ic_responder_clipboard),
                        new KpiItem("Responding", FILTER_RESPONDING, Color.parseColor("#EFF6FF"), Color.parseColor("#BFDBFE"), Color.parseColor("#1D4ED8"), R.drawable.ic_responder_medical),
                        new KpiItem("Completed", FILTER_COMPLETED, Color.parseColor("#ECFDF5"), Color.parseColor("#A7F3D0"), Color.parseColor("#16865C"), R.drawable.ic_responder_check)
                };
                List<MenuItemConfig> menu = new ArrayList<>();
                menu.add(new MenuItemConfig("Emergency Reports", "Casualty counts & incoming medical dispatches", FILTER_ALL, R.drawable.ic_reports, Color.parseColor("#FEF2F2"), Color.parseColor("#B91C1C")));
                menu.add(new MenuItemConfig("Active Responses", "Field emergency medical care & referrals", FILTER_RESPONDING, R.drawable.ic_responder_medical, Color.parseColor("#EFF6FF"), Color.parseColor("#1D4ED8")));
                menu.add(new MenuItemConfig("Accident Map", "Live GPS route to casualty location", ACTION_MAP, R.drawable.ic_responder_map, Color.parseColor("#E0F2FE"), Color.parseColor("#0369A1")));
                menu.add(new MenuItemConfig("Response History", "Completed & referred medical response archive", ACTION_HISTORY, R.drawable.ic_responder_history, Color.parseColor("#ECFDF5"), Color.parseColor("#16865C")));
                menu.add(new MenuItemConfig("Notifications", "Emergency dispatch & triage alerts", ACTION_ALERTS, R.drawable.ic_bell, Color.parseColor("#FEF2F2"), Color.parseColor("#DC2626")));

                List<FilterTab> tabs = new ArrayList<>();
                tabs.add(new FilterTab("All Emergency", FILTER_ALL));
                tabs.add(new FilterTab("Pending", FILTER_PENDING));
                tabs.add(new FilterTab("Responding", FILTER_RESPONDING));
                tabs.add(new FilterTab("Referred", FILTER_REFERRED));

                return new ResponderAgencyConfig(
                        AgencyType.RED_CROSS,
                        "RED_CROSS",
                        "Red Cross Dashboard",
                        "Philippine Red Cross – Emergency Medical",
                        "Emergency Medical Care & Triage Response",
                        "EMERGENCY MEDICAL",
                        "Philippine Red Cross – Bukidnon Chapter",
                        "Poblacion, Valencia City, Bukidnon",
                        "(088) 828-1234",
                        "tel:0888281234",
                        7.9018,
                        125.0912,
                        Color.parseColor("#B91C1C"),
                        Color.parseColor("#DC2626"),
                        Color.parseColor("#FEF2F2"),
                        Color.parseColor("#FECACA"),
                        "Emergency Reports",
                        "Response History",
                        "Red Cross Notifications",
                        "Red Cross Medical Response",
                        "Manage Response",
                        "Field Medical Assistance Notes",
                        "Record patient triage, injuries treated, first aid given, or referral notes...",
                        "1. Accept Emergency Request",
                        "2. Mark Responding / En Route",
                        "3. Mark On Scene (Triage)",
                        "4. Mark Response Completed",
                        new String[]{
                                "Patient airway, breathing & circulation checked",
                                "Field emergency first aid & bleeding control done",
                                "Injured count & severity metrics documented",
                                "Prepared for transport or Medical Center referral"
                        },
                        kpis,
                        menu,
                        tabs
                );
            }
        }
    }

    /**
     * Collects deduplicated incidents visible to this responder agency from API, global store, and local session.
     */
    public List<JSONObject> collectVisibleReports(SessionManager sessionManager, @Nullable JSONArray apiDispatches, boolean includeHistory) {
        List<JSONObject> result = new ArrayList<>();
        Set<String> seenRefs = new HashSet<>();
        long now = System.currentTimeMillis();
        long oneMonthMillis = 30L * 24 * 60 * 60 * 1000L;

        JSONArray[] sources = includeHistory
                ? new JSONArray[]{
                        apiDispatches,
                        ValenciaGlobalIncidentStore.getReports(),
                        sessionManager.getLocalReports(),
                        ValenciaGlobalIncidentStore.getResolvedHistory(),
                        sessionManager.getResolvedHistory()
                }
                : new JSONArray[]{
                        apiDispatches,
                        ValenciaGlobalIncidentStore.getReports(),
                        sessionManager.getLocalReports()
                };

        for (JSONArray arr : sources) {
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject rep = arr.optJSONObject(i);
                if (rep == null) continue;
                String ref = rep.optString("incident_reference", "").trim();
                if (ref.isEmpty() || seenRefs.contains(ref)) continue;

                long ts = rep.optLong("timestamp_millis", now);
                if (!includeHistory && (now - ts > oneMonthMillis)) continue;

                if (belongsToAgency(rep, apiDispatches != null && arr == apiDispatches)) {
                    seenRefs.add(ref);
                    result.add(rep);
                }
            }
        }
        return result;
    }

    public boolean belongsToAgency(JSONObject report, boolean fromDirectApi) {
        if (fromDirectApi) return true;
        String assigned = report.optString("assigned_responders", "").toUpperCase(Locale.ROOT).trim();
        String assignedAgency = report.optString("assigned_agency", "").toUpperCase(Locale.ROOT).trim();
        String referredTo = report.optString("referred_to", "").toUpperCase(Locale.ROOT).trim();
        String combined = (assigned + " " + assignedAgency + " " + referredTo).trim();

        // If no agency was explicitly tagged (e.g., direct guest/citizen report in demo mode), make visible so responders can triage
        if (combined.isEmpty()) return true;

        switch (agencyType) {
            case PNP:
                return combined.contains("PNP") || combined.contains("POLICE");
            case FIRE_STATION:
                return combined.contains("BFP") || combined.contains("FIRE");
            case MEDICAL_CENTER:
                return combined.contains("MED") || combined.contains("HEMS") || combined.contains("HOSPITAL") || combined.contains("VALENCIA MEDICAL");
            case RED_CROSS:
                return combined.contains("RED") || combined.contains("CROSS") || combined.contains("CDRRMO") || combined.contains("MED");
            case CDRRMO:
                return combined.contains("CDRRMO") || combined.contains("RED") || combined.contains("RESCUE");
            default:
                return true;
        }
    }

    public boolean isCompletedStatus(String status) {
        String s = normalizeStatus(status);
        return "RESOLVED".equals(s) || "COMPLETED".equals(s) || "ARCHIVED".equals(s);
    }

    public boolean isReferredStatus(String status) {
        return "REFERRED".equals(normalizeStatus(status));
    }

    public boolean isActiveStatus(String status) {
        String s = normalizeStatus(status);
        if (isCompletedStatus(s) || "REJECTED".equals(s) || "CANCELLED".equals(s) || "DECLINED".equals(s)) {
            return false;
        }
        // A REFERRED case is handed off for Red Cross / CDRRMO, but actively incoming for Valencia Medical Center
        if ("REFERRED".equals(s) && agencyType != AgencyType.MEDICAL_CENTER) {
            return false;
        }
        return true;
    }

    public boolean matchesFilter(JSONObject report, String filterKey) {
        if (filterKey == null || filterKey.isEmpty() || FILTER_ALL.equals(filterKey)) {
            return isActiveStatus(report.optString("current_status", "DISPATCHED"));
        }

        String status = normalizeStatus(report.optString("current_status", "DISPATCHED"));
        String type = report.optString("incident_type", "").toUpperCase(Locale.ROOT);
        int injured = extractInjuredCount(report);

        switch (filterKey) {
            case FILTER_COMPLETED:
                if (agencyType == AgencyType.RED_CROSS || agencyType == AgencyType.CDRRMO) {
                    return isCompletedStatus(status) || isReferredStatus(status);
                }
                return isCompletedStatus(status);
            case FILTER_REFERRED:
                return isReferredStatus(status);
            case FILTER_NEW:
            case FILTER_PENDING:
                return "PENDING".equals(status) || "SUBMITTED".equals(status) || "UNDER_REVIEW".equals(status)
                        || "DISPATCHED".equals(status) || "VERIFIED".equals(status);
            case FILTER_ASSIGNED:
                return "ASSIGNED".equals(status) || "DISPATCHED".equals(status) || "ACCEPTED".equals(status);
            case FILTER_INVESTIGATION:
                return "ACCEPTED".equals(status) || "RESPONDING".equals(status) || "EN_ROUTE".equals(status)
                        || "ON_SCENE".equals(status) || "IN_PROGRESS".equals(status) || "UNDER_INVESTIGATION".equals(status);
            case FILTER_RESPONDING:
            case FILTER_ACTIVE:
                return "ACCEPTED".equals(status) || "RESPONDING".equals(status) || "EN_ROUTE".equals(status)
                        || "ON_SCENE".equals(status) || "IN_PROGRESS".equals(status);
            case FILTER_FIRE:
                return isActiveStatus(status) && (type.contains("FIRE") || type.contains("HAZARD") || type.contains("RESCUE"));
            case FILTER_INCOMING:
                return isReferredStatus(status) || "PENDING".equals(status) || "DISPATCHED".equals(status)
                        || "ASSIGNED".equals(status) || "RESPONDING".equals(status) || "EN_ROUTE".equals(status);
            case FILTER_MEDICAL_ALERTS:
                return isActiveStatus(status) && (type.contains("MEDICAL") || type.contains("ROAD") || injured > 0 || isReferredStatus(status));
            default:
                return isActiveStatus(status);
        }
    }

    public int countForFilter(List<JSONObject> allReportsWithHistory, String filterKey) {
        int count = 0;
        for (JSONObject r : allReportsWithHistory) {
            if (matchesFilter(r, filterKey)) count++;
        }
        return count;
    }

    public int[] computeKpiCounts(List<JSONObject> allReportsWithHistory) {
        int[] counts = new int[4];
        for (int i = 0; i < 4 && i < kpis.length; i++) {
            counts[i] = countForFilter(allReportsWithHistory, kpis[i].filterKey);
        }
        return counts;
    }

    public static String normalizeStatus(@Nullable String status) {
        if (status == null || status.trim().isEmpty()) return "PENDING";
        return status.trim().toUpperCase(Locale.ROOT);
    }

    public static int extractVehiclesCount(JSONObject report) {
        if (report == null) return 1;
        if (report.has("number_of_vehicles")) return Math.max(0, report.optInt("number_of_vehicles", 1));
        String type = report.optString("incident_type", "").toUpperCase(Locale.ROOT);
        if (type.contains("ROAD") || type.contains("COLLISION")) return 2;
        if (type.contains("FIRE")) return 0;
        return 1;
    }

    public static int extractPeopleCount(JSONObject report) {
        if (report == null) return 1;
        if (report.has("number_of_people")) return Math.max(1, report.optInt("number_of_people", 1));
        String type = report.optString("incident_type", "").toUpperCase(Locale.ROOT);
        if (type.contains("ROAD") || type.contains("MEDICAL")) return 2;
        return 1;
    }

    public static int extractInjuredCount(JSONObject report) {
        if (report == null) return 0;
        if (report.has("number_of_injured")) return Math.max(0, report.optInt("number_of_injured", 0));
        String type = report.optString("incident_type", "").toUpperCase(Locale.ROOT);
        if (type.contains("MEDICAL")) return 1;
        return 0;
    }

    public static void styleStatusPill(TextView badge, @Nullable String status) {
        if (badge == null) return;
        String s = normalizeStatus(status);
        badge.setText(s.replace("_", " "));

        int bgColor;
        int textColor;
        if ("RESOLVED".equals(s) || "COMPLETED".equals(s)) {
            bgColor = Color.parseColor("#DCFCE7");
            textColor = Color.parseColor("#166534");
        } else if ("REFERRED".equals(s)) {
            bgColor = Color.parseColor("#CCFBF1");
            textColor = Color.parseColor("#0F766E");
        } else if ("ON_SCENE".equals(s)) {
            bgColor = Color.parseColor("#FEE2E2");
            textColor = Color.parseColor("#B91C1C");
        } else if ("RESPONDING".equals(s) || "EN_ROUTE".equals(s) || "IN_PROGRESS".equals(s) || "UNDER_INVESTIGATION".equals(s)) {
            bgColor = Color.parseColor("#DBEAFE");
            textColor = Color.parseColor("#1D4ED8");
        } else if ("ACCEPTED".equals(s) || "VERIFIED".equals(s)) {
            bgColor = Color.parseColor("#E0E7FF");
            textColor = Color.parseColor("#3730A3");
        } else if ("REJECTED".equals(s) || "DECLINED".equals(s)) {
            bgColor = Color.parseColor("#F1F5F9");
            textColor = Color.parseColor("#475569");
        } else {
            bgColor = Color.parseColor("#FEF3C7");
            textColor = Color.parseColor("#92400E");
        }

        GradientDrawable pill = new GradientDrawable();
        pill.setShape(GradientDrawable.RECTANGLE);
        pill.setCornerRadius(20f);
        pill.setColor(bgColor);
        badge.setBackground(pill);
        badge.setTextColor(textColor);
    }

    public static int statusAccentColor(@Nullable String status) {
        String s = normalizeStatus(status);
        if ("RESOLVED".equals(s) || "COMPLETED".equals(s)) return Color.parseColor("#16865C");
        if ("REFERRED".equals(s)) return Color.parseColor("#0F766E");
        if ("ON_SCENE".equals(s)) return Color.parseColor("#DC2626");
        if ("RESPONDING".equals(s) || "EN_ROUTE".equals(s) || "IN_PROGRESS".equals(s)) return Color.parseColor("#1D4ED8");
        if ("ACCEPTED".equals(s) || "VERIFIED".equals(s)) return Color.parseColor("#4338CA");
        if ("REJECTED".equals(s) || "DECLINED".equals(s)) return Color.parseColor("#64748B");
        return Color.parseColor("#D97706");
    }

    public static String formatIncidentType(@Nullable String rawType) {
        if (rawType == null || rawType.trim().isEmpty()) return "Emergency Incident";
        String[] parts = rawType.replace("_", " ").toLowerCase(Locale.ROOT).split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" ");
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }
}
