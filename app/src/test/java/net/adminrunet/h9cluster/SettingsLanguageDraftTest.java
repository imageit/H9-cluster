package net.adminrunet.h9cluster;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Bundle;

import net.adminrunet.h9cluster.skins.SkinRegistry;
import net.adminrunet.h9cluster.skins.SkinSettings;
import net.adminrunet.h9cluster.skins.horizon.HorizonSettingsProvider;

import java.util.Collections;

import java.lang.reflect.Field;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** Changing language rebuilds the settings screen; unsaved edits must survive that. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class SettingsLanguageDraftTest {
    @Before
    public void prepare() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences(SkinPreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().clear().commit();
        SkinPreferences.setSelectedSkin(context, SkinRegistry.HORIZON);
    }

    @Test
    public void unsavedEditsComeBackAfterTheScreenIsRebuilt() throws Exception {
        ActivityController<SettingsActivity> first =
                Robolectric.buildActivity(SettingsActivity.class).setup();
        Bundle state = new Bundle();
        try {
            SkinSettingsSession session = session(first.get());
            session.setGearNumberVisible(false);
            session.selectFuelTankCapacity(65);
            first.saveInstanceState(state);
        } finally {
            first.pause().stop().destroy();
        }

        ActivityController<SettingsActivity> second =
                Robolectric.buildActivity(SettingsActivity.class).create(state);
        try {
            SkinSettingsSession.Snapshot draft = session(second.get()).snapshot();
            assertFalse(draft.gearNumberVisible);
            assertEquals(65, draft.fuelTankCapacityLiters);
            Context context = RuntimeEnvironment.getApplication();
            assertTrue("Nothing was saved to preferences",
                    SkinPreferences.isGearNumberVisible(context));
        } finally {
            second.destroy();
        }
    }

    @Test
    public void draftsOfOtherThemesSurviveTheRebuild() throws Exception {
        ActivityController<SettingsActivity> first =
                Robolectric.buildActivity(SettingsActivity.class).setup();
        Bundle state = new Bundle();
        try {
            SkinSettingsSession session = session(first.get());
            // Swap the Horizon gauges, then move to Simple without saving.
            session.updateSettings(SkinSettings.fromValues(Collections.singletonMap(
                    HorizonSettingsProvider.SWAP_PRIMARY_GAUGES, true)));
            session.selectSkin(SkinRegistry.SIMPLE);
            first.saveInstanceState(state);
        } finally {
            first.pause().stop().destroy();
        }

        ActivityController<SettingsActivity> second =
                Robolectric.buildActivity(SettingsActivity.class).create(state);
        try {
            SkinSettingsSession session = session(second.get());
            assertEquals(SkinRegistry.SIMPLE, session.snapshot().skinId);
            session.selectSkin(SkinRegistry.HORIZON);
            assertTrue(session.snapshot().settings.getBoolean(
                    HorizonSettingsProvider.SWAP_PRIMARY_GAUGES, false));
        } finally {
            second.destroy();
        }
    }

    private static SkinSettingsSession session(SettingsActivity activity) throws Exception {
        Field field = SettingsActivity.class.getDeclaredField("session");
        field.setAccessible(true);
        return (SkinSettingsSession) field.get(activity);
    }
}
