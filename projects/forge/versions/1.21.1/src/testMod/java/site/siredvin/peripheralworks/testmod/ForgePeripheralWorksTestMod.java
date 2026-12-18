package site.siredvin.peripheralworks.testmod;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import site.siredvin.testiarium.Testiarium;
import site.siredvin.testiarium.cct.CctComputers;
import site.siredvin.testiarium.cct.CctFixtureCommands;
import site.siredvin.testiarium.fixture.client.ForgeClientTestHooks;

@Mod("peripheralworks_testmod")
public final class ForgePeripheralWorksTestMod {
    public ForgePeripheralWorksTestMod() {
        CctComputers.INSTANCE.initialize();
        NeoForge.EVENT_BUS.addListener(ForgePeripheralWorksTestMod::onServerStarting);
        Testiarium.register(PeripheralWorksGameTests.class);
        Testiarium.register(ForgeRecipeConditionsGameTests.class);
        try {
            if (ModList.get().isLoaded("gtceu")) {
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.GTCEUPeripheralGameTests"));
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.GTCEUInfoGameTests"));
            }
            if (ModList.get().isLoaded("ars_nouveau")) {
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.ArsMagicTomeGameTests"));
            }
            if (ModList.get().isLoaded("hostilenetworks")) {
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.NeuralNetworksGameTests"));
            }
            if (ModList.get().isLoaded("extrahnn")) {
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.ExtraNeuralNetworksGameTests"));
            }
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(exception);
        }
        if (ModList.get().isLoaded("ae2")) {
            try {
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.AE2GameTests"));
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.AE2CraftingJobsGameTests"));
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.AE2ConfigurableObjectsGameTests"));
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.AE2WirelessTerminalGameTests"));
                Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.AE2PatternPedestalGameTests"));
            } catch (ClassNotFoundException exception) {
                throw new IllegalStateException(exception);
            }
        }
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientTests.register();
        }
    }

    private static void onServerStarting(ServerStartingEvent event) {
        CctComputers.INSTANCE.reset();
        CctFixtureCommands.INSTANCE.importFiles(event.getServer());
    }

    private static final class ClientTests {
        private static void register() {
            Testiarium.register(NetworkManagerClientGameTests.class);
            if (ModList.get().isLoaded("ae2")) {
                try {
                    Testiarium.register(Class.forName("site.siredvin.peripheralworks.testmod.AE2PatternPedestalClientGameTests"));
                } catch (ClassNotFoundException exception) {
                    throw new IllegalStateException(exception);
                }
            }
            if (System.getProperty("testiarium.client") == null) {
                return;
            }
            // Opening a world on a timer can interrupt the initial resource reload on slow clients.
            ForgeClientTestHooks.register();
        }
    }
}
