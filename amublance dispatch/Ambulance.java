/**
 * Ambulance.java
 * ─────────────────────────────────────────────────────────────
 * Represents a single ambulance unit in the hospital fleet.
 * States: AVAILABLE (idle) or ON_DUTY (assigned to emergency).
 * ─────────────────────────────────────────────────────────────
 */
public class Ambulance {

    private int       id;
    private boolean   available;
    private Emergency currentJob;
    private int       totalDispatches;

    public Ambulance(int id) {
        this.id              = id;
        this.available       = true;
        this.currentJob      = null;
        this.totalDispatches = 0;
    }

    // ── Assign to an emergency ───────────────────────────────────
    public void assign(Emergency emergency) {
        this.available  = false;
        this.currentJob = emergency;
        this.totalDispatches++;
        emergency.setStatus("DISPATCHED");
    }

    // ── Release after mission complete ───────────────────────────
    public void release() {
        if (currentJob != null) currentJob.setStatus("COMPLETED");
        this.currentJob = null;
        this.available  = true;
    }

    // ── Getters ──────────────────────────────────────────────────
    public int       getId()               { return id; }
    public boolean   isAvailable()         { return available; }
    public Emergency getCurrentJob()       { return currentJob; }
    public int       getTotalDispatches()  { return totalDispatches; }
    public String    getLabel()            { return String.format("AMB-%02d", id); }

    public String getStatusString() {
        if (available) return "Available";
        return "On Duty → " + (currentJob != null ? currentJob.getPatientName() : "—");
    }

    @Override
    public String toString() {
        return getLabel() + " [" + getStatusString() + "] | Trips: " + totalDispatches;
    }
}
