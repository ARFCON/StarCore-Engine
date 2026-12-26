package perf.galaxy.mod;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import java.util.Map;

/** Classifies the battle entry so only ordinary campaign fleet encounters write the temp save. */
public final class BattleModeContext {
    public enum Kind {
        NORMAL_ENCOUNTER("normal-encounter", "普通战役遭遇"),
        CAMPAIGN_MISSION("campaign-mission-or-direct", "战役任务/直接战斗"),
        SIMULATION("simulation", "模拟战斗");

        private final String id;
        private final String label;

        Kind(final String id, final String label) {
            this.id = id;
            this.label = label;
        }

        public String id() {
            return id;
        }

        public String label() {
            return label;
        }
    }

    /** Pure observation inputs so classification can be unit-tested without a running game. */
    public static final class Signals {
        public final boolean inCampaignState;
        public final boolean simulatorSession;
        public final boolean simulatorFlag;
        public final boolean missionFlag;
        public final boolean fleetDialogPlugin;
        public final boolean campaignFleetTarget;

        public Signals(final boolean inCampaignState, final boolean simulatorSession, final boolean simulatorFlag,
                       final boolean missionFlag, final boolean fleetDialogPlugin, final boolean campaignFleetTarget) {
            this.inCampaignState = inCampaignState;
            this.simulatorSession = simulatorSession;
            this.simulatorFlag = simulatorFlag;
            this.missionFlag = missionFlag;
            this.fleetDialogPlugin = fleetDialogPlugin;
            this.campaignFleetTarget = campaignFleetTarget;
        }
    }

    private BattleModeContext() {
    }

    public static Kind classify(final Signals signals) {
        if (signals == null) return Kind.CAMPAIGN_MISSION;
        if (signals.simulatorSession || signals.simulatorFlag) return Kind.SIMULATION;
        if (signals.missionFlag || !signals.inCampaignState) return Kind.CAMPAIGN_MISSION;
        if (!signals.fleetDialogPlugin || !signals.campaignFleetTarget) return Kind.CAMPAIGN_MISSION;
        return Kind.NORMAL_ENCOUNTER;
    }

    /** Only an ordinary in-campaign hostile-fleet dialog encounter saves before battle. */
    public static boolean shouldSaveTemp(final Kind kind) {
        return kind == Kind.NORMAL_ENCOUNTER;
    }

    public static Kind observe(final SectorEntityToken target) {
        boolean inCampaign = false;
        try {
            inCampaign = Global.getSettings().isInCampaignState();
        } catch (Throwable ignored) {
            // A missing setting is treated as a non-campaign/direct context (no save).
        }
        boolean simulatorSession = simulatorSessionToken();
        boolean simulatorFlag = false;
        boolean missionFlag = false;
        try {
            Class<?> engineType = Class.forName("com.fs.starfarer.combat.CombatEngine");
            Object engine = engineType.getMethod("getInstance").invoke(null);
            if (engine != null) {
                simulatorFlag = isTrue(engine, "isSimulation") || isTrue(engine, "isInCampaignSim")
                        || isTrue(engine, "isInMissionSim");
                missionFlag = isTrue(engine, "isMission");
            }
        } catch (Throwable ignored) {
            // CombatEngine may not exist yet during headless/fixture checks.
        }
        return classify(new Signals(inCampaign, simulatorSession, simulatorFlag, missionFlag,
                fleetDialogOpen(), target instanceof CampaignFleetAPI));
    }

    private static boolean fleetDialogOpen() {
        try {
            CampaignUIAPI ui = Global.getSector().getCampaignUI();
            InteractionDialogAPI current = ui == null ? null : ui.getCurrentInteractionDialog();
            return current != null && current.getPlugin() instanceof FleetInteractionDialogPluginImpl;
        } catch (Throwable ignored) {
            // No current campaign dialog means this is not the ordinary fleet-interaction entry.
            return false;
        }
    }


    private static boolean isTrue(final Object target, final String method) {
        try {
            Object value = target.getClass().getMethod(method).invoke(target);
            return Boolean.TRUE.equals(value);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean simulatorSessionToken() {
        try {
            Class<?> appType = Class.forName("com.fs.state.AppDriver");
            Object app = appType.getMethod("getInstance").invoke(null);
            Object session = appType.getMethod("getSession").invoke(app);
            return session instanceof Map && ((Map<?, ?>) session).containsKey("run combat simulator");
        } catch (Throwable ignored) {
            return false;
        }
    }
}
