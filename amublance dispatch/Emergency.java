/**
 * Emergency.java
 * ─────────────────────────────────────────────────────────────
 * Represents one emergency call received by the dispatch centre.
 *
 * TSI (Traffic Severity Index) Formula
 * ──────────────────────────────────────
 *   rawTSI   = (medicalSeverity × 0.5) + (distance × 0.3) + (trafficLoad × 0.2)
 *   finalTSI = rawTSI × timeMultiplier
 *
 *   trafficLoad   = distance × zoneCongestionFactor   [Level 2 – Zone Map]
 *   timeMultiplier = f(hour of day)                   [Level 1 – Time Weight]
 *
 * Level 1 – Time-of-Day Multipliers
 *   00–05  → ×1.1  (late night)
 *   06–09  → ×1.4  (morning rush)
 *   10–16  → ×1.0  (normal day)
 *   17–20  → ×1.5  (evening peak)
 *   21–23  → ×1.0  (normal evening)
 *
 * Level 2 – Zone Congestion Factors
 *   Zone A → ×1.0  Zone B → ×1.2  Zone C → ×1.5
 *   Zone D → ×1.3  Zone E → ×1.8
 * ─────────────────────────────────────────────────────────────
 */
public class Emergency implements Comparable<Emergency> {

    private static int idCounter = 1;

    private int    id;
    private String patientName;
    private int    medicalSeverity;   // 1–10
    private double distance;          // km from hospital
    private String zone;              // A–E
    private int    hour;              // 0–23
    private double tsi;               // final computed TSI
    private String status;            // WAITING / DISPATCHED / COMPLETED

    // ── Constructor ─────────────────────────────────────────────
    public Emergency(String patientName, int medicalSeverity,
                     double distance, String zone, int hour) {
        this.id              = idCounter++;
        this.patientName     = patientName;
        this.medicalSeverity = medicalSeverity;
        this.distance        = distance;
        this.zone            = zone.toUpperCase();
        this.hour            = hour;
        this.status          = "WAITING";
        this.tsi             = calculateTSI();
    }

    // ── Level 2: Zone Congestion Factor ─────────────────────────
    public static double getZoneCongestionFactor(String zone) {
        switch (zone.toUpperCase()) {
            case "A": return 1.0;
            case "B": return 1.2;
            case "C": return 1.5;
            case "D": return 1.3;
            case "E": return 1.8;
            default:  return 1.0;
        }
    }

    // ── Level 1: Time-of-Day Multiplier ─────────────────────────
    public static double getTimeMultiplier(int hour) {
        if (hour >= 0  && hour <= 5)  return 1.1;
        if (hour >= 6  && hour <= 9)  return 1.4;
        if (hour >= 10 && hour <= 16) return 1.0;
        if (hour >= 17 && hour <= 20) return 1.5;
        return 1.0;
    }

    // ── TSI Calculation (core formula) ───────────────────────────
    private double calculateTSI() {
        double zoneFactor  = getZoneCongestionFactor(zone);
        double trafficLoad = distance * zoneFactor;            // Level 2
        double rawTSI      = (medicalSeverity * 0.5)
                           + (distance        * 0.3)
                           + (trafficLoad     * 0.2);
        double multiplier  = getTimeMultiplier(hour);          // Level 1
        return Math.round(rawTSI * multiplier * 100.0) / 100.0;
    }

    // ── Comparable: descending TSI → Max-Heap ───────────────────
    @Override
    public int compareTo(Emergency other) {
        return Double.compare(other.tsi, this.tsi);
    }

    // ── Human-readable labels ────────────────────────────────────
    public String getTimePeriodLabel() {
        double m = getTimeMultiplier(hour);
        if (m == 1.5) return "Evening Rush ×1.5";
        if (m == 1.4) return "Morning Rush ×1.4";
        if (m == 1.1) return "Late Night   ×1.1";
        return             "Normal       ×1.0";
    }

    public static String getZoneDescription(String zone) {
        switch (zone.toUpperCase()) {
            case "A": return "Zone A – Outskirts (×1.0)";
            case "B": return "Zone B – Suburban  (×1.2)";
            case "C": return "Zone C – City Ctr  (×1.5)";
            case "D": return "Zone D – Industrial(×1.3)";
            case "E": return "Zone E – Market    (×1.8)";
            default:  return "Zone " + zone;
        }
    }

    public static String getZoneName(String zone) {
        switch (zone.toUpperCase()) {
            case "A": return "Outskirts";
            case "B": return "Suburban";
            case "C": return "City Centre";
            case "D": return "Industrial";
            case "E": return "Market";
            default:  return zone;
        }
    }

    // ── Getters ──────────────────────────────────────────────────
    public int    getId()              { return id; }
    public String getPatientName()     { return patientName; }
    public int    getMedicalSeverity() { return medicalSeverity; }
    public double getDistance()        { return distance; }
    public String getZone()            { return zone; }
    public int    getHour()            { return hour; }
    public double getTsi()             { return tsi; }
    public String getStatus()          { return status; }
    public void   setStatus(String s)  { this.status = s; }

    public static void resetCounter()  { idCounter = 1; }

    @Override
    public String toString() {
        return String.format("[E#%02d] %s | Sev:%d | %.1fkm | Zone:%s | TSI:%.2f | %s",
                id, patientName, medicalSeverity, distance, zone, tsi, status);
    }
}
