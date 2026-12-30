package net.megonha.ucdm;

import net.megonha.ucdm.client.SauronRenderer;
import net.megonha.ucdm.client.BossBarStyles;
import net.megonha.ucdm.client.MeteorRenderer;
import net.megonha.ucdm.client.ZasworderRenderer;
import net.megonha.ucdm.client.ZasworderClientPayloads;
import net.megonha.ucdm.client.SlashVisualRenderer;
import net.megonha.ucdm.client.GaiaRenderer;
import net.megonha.ucdm.client.FloralBombRenderer;
import net.megonha.ucdm.client.SolarBeamRenderer;
import net.megonha.ucdm.client.MonochromaticRenderer;
import net.megonha.ucdm.client.StellarMeteorRenderer;
import net.megonha.ucdm.client.PenasydRenderer;
import net.megonha.ucdm.client.GoldSpearRenderer;
import net.megonha.ucdm.client.GoldSpearModel;
import net.megonha.ucdm.client.SandWaveRenderer;
import net.megonha.ucdm.client.GreedWebRenderer;
import net.megonha.ucdm.client.KakarekoRenderer;
import net.megonha.ucdm.client.TerrorTornadoRenderer;
import net.megonha.ucdm.client.VankyuRenderer;
import net.megonha.ucdm.client.VankyuModel;
import net.megonha.ucdm.client.CryogenicBladeModel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@Mod(value = UCDM.MODID, dist = Dist.CLIENT)
public class UCDMClient {
    public UCDMClient(IEventBus bus) {
        bus.addListener(this::renderers);
        bus.addListener(net.megonha.ucdm.client.NecromancyRender::registerShaders);
        bus.addListener(this::layers);
        bus.addListener((net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) -> event.register(net.megonha.ucdm.client.TattletoadRenderer.ROD));
        bus.addListener(this::golemLayer);
        bus.addListener(net.megonha.ucdm.client.KakarekoPlushRenderer::registerItem);
        bus.addListener(net.megonha.ucdm.client.CageTrapRenderer::registerItem);
        bus.addListener(net.megonha.ucdm.client.CageTrapRenderer::models);
        bus.addListener(net.megonha.ucdm.client.FlippersModel::registerItem);
        bus.addListener(net.megonha.ucdm.client.LurkerBootsModel::registerItem);
        bus.addListener(net.megonha.ucdm.client.LiquidsClient::register);
        bus.addListener(net.megonha.ucdm.client.LiquidsClient::setup);
        bus.addListener(this::particles);
        bus.addListener(this::menus);
        bus.addListener(this::guiLayers);
        // The grappling hook launcher shows its muzzle empty while the hook is out.
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            net.minecraft.client.renderer.item.ItemProperties.register(net.megonha.ucdm.entity.MonsterUpdate4.GIGA_LURKER_TRUMPET.get(), net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "tooting"),
                    (stack, level, holder, seed) -> holder != null && holder.isUsingItem() && holder.getUseItem() == stack ? 1 : 0);
            for (var hook : java.util.List.of(net.megonha.ucdm.entity.MonsterUpdate6.GRAPPLING_HOOK, net.megonha.ucdm.entity.MonsterUpdate4.REINFORCED_GRAPPLING_HOOK))
                net.minecraft.client.renderer.item.ItemProperties.register(hook.get(), net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "launched"),
                        (stack, level, entity, seed) -> entity instanceof net.minecraft.world.entity.player.Player player
                                && (player.getMainHandItem() == stack || player.getOffhandItem() == stack)
                                && net.megonha.ucdm.entity.GrapplingHookItem.hookOf(player) != null ? 1 : 0);
        }));
        // Arsenal Update: the metal bows draw, the Stegas shield is raised, and the bows zoom like the vanilla one.
        bus.addListener(net.megonha.ucdm.client.ArsenalClient::itemProperties);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.ArsenalClient::fov);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.TerminalHud::tick);
        // The banana signs' textures (entity/signs/banana.png and entity/signs/hanging/banana.png).
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) -> event.enqueueWork(() ->
                net.minecraft.client.renderer.Sheets.addWoodType(net.megonha.ucdm.block.BananaWood.WOOD)));
        NeoForge.EVENT_BUS.addListener(ZasworderClientPayloads::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.PrimordialOxidation::tooltip);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.PrimordialEnergy::tooltip);
        NeoForge.EVENT_BUS.addListener(SlashVisualRenderer::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.XalthurionMind::input);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.XalthurionMind::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.CameraShake::camera);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.TerrorShiver::shake);
        NeoForge.EVENT_BUS.addListener(SlashVisualRenderer::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.RustPortalRenderer::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.RustPortalRenderer::render);
        NeoForge.EVENT_BUS.addListener(SolarBeamRenderer::tick);
        NeoForge.EVENT_BUS.addListener(SolarBeamRenderer::render);
        NeoForge.EVENT_BUS.addListener(BossBarStyles::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.ElectroniteEffects::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.ElectroniteEffects::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.ScathraxBlood::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.ScathraxBlood::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.ScathraxBlood::fog);
        NeoForge.EVENT_BUS.addListener(BossBarStyles::logout);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.AerocolossusEffects::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.AerocolossusEffects::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PyrotitanEffects::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PyrotitanEffects::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PyrotitanEffects::fog);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PyrotitanEffects::fogColor);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.NightmareVision::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.NightmareVision::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.NightmareVision::fog);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.NightmareVision::fogColor);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.NightmareVision::fov);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PenasydVision::input);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PenasydVision::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PenasydVision::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PenasydVision::fog);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PenasydVision::fogColor);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.PenasydVision::gild);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.ScathraxVision::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.SalamanderSight::fog);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.SalamanderSight::fogColor);
        net.megonha.ucdm.client.StalkVeil.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.LightEffects::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.LightEffects::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.MonochromeWorldEffect::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.MonochromeWorldEffect::render);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.MonochromeWorldEffect::drain);
        bus.addListener(net.megonha.ucdm.client.MonochromeWorldEffect::registerShaders);
        bus.addListener(net.megonha.ucdm.client.LightEchoRenderer::registerShaders);
        bus.addListener(net.megonha.ucdm.client.ColorlessStatueRenderer::blockColours);
        bus.addListener(net.megonha.ucdm.client.ColorlessStatueRenderer::itemColours);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.DryoskelRenderers::tintMinions);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, net.megonha.ucdm.client.DryoskelSpellRenderers::hang);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.megonha.ucdm.client.DryoskelSpellRenderers::unhang);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.DryoskelSpellRenderers::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.DryoskelSpellRenderers::camera);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.client.NecromancyRender::render);
    }

    private void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(net.megonha.ucdm.trap.CageTraps.BLOCK_ENTITY.get(), net.megonha.ucdm.client.CageTrapRenderer::new);
        event.registerBlockEntityRenderer(net.megonha.ucdm.block.KakarekoPlush.BLOCK_ENTITY.get(), net.megonha.ucdm.client.KakarekoPlushRenderer::new);
        event.registerEntityRenderer(UCDM.SAURON.get(), SauronRenderer::new);
        event.registerEntityRenderer(UCDM.METEOR.get(), MeteorRenderer::new);
        event.registerEntityRenderer(UCDM.SAURON_FIREBALL.get(), net.megonha.ucdm.client.SauronFireballRenderer::new);
        event.registerEntityRenderer(UCDM.ZASWORDER.get(), ZasworderRenderer::new);
        event.registerEntityRenderer(UCDM.GAIA.get(), GaiaRenderer::new);
        event.registerEntityRenderer(UCDM.FLORAL_BOMB.get(), FloralBombRenderer::new);
        event.registerBlockEntityRenderer(net.megonha.ucdm.ritual.Summons.COLORLESS_STATUE_ENTITY.get(), net.megonha.ucdm.client.ColorlessStatueRenderer::new);
        event.registerEntityRenderer(UCDM.LIGHT_MIRROR.get(), net.megonha.ucdm.client.LightMirrorRenderer::new);
        event.registerEntityRenderer(UCDM.LIGHT_ECHO.get(), net.megonha.ucdm.client.LightEchoRenderer::new);
        event.registerEntityRenderer(UCDM.MONOCHROMATIC.get(), MonochromaticRenderer::new);
        event.registerEntityRenderer(UCDM.STAR_METEOR.get(), StellarMeteorRenderer::new);
        event.registerEntityRenderer(UCDM.PENASYD.get(), PenasydRenderer::new);
        event.registerEntityRenderer(UCDM.GOLD_SPEAR.get(), GoldSpearRenderer::new);
        event.registerEntityRenderer(UCDM.SAND_WAVE.get(), SandWaveRenderer::new);
        event.registerEntityRenderer(UCDM.GREED_WEB.get(), GreedWebRenderer::new);
        event.registerEntityRenderer(UCDM.SAND_MOUND.get(), net.megonha.ucdm.client.PenasydSpellRenderers.Mound::new);
        event.registerEntityRenderer(UCDM.SAND_FUNNEL.get(), net.megonha.ucdm.client.PenasydSpellRenderers.Funnel::new);
        event.registerEntityRenderer(UCDM.FOOLS_GOLD.get(), net.megonha.ucdm.client.PenasydSpellRenderers.Fool::new);
        event.registerEntityRenderer(UCDM.GOLD_RAIN.get(), net.megonha.ucdm.client.PenasydSpellRenderers.Rain::new);
        event.registerEntityRenderer(UCDM.STORM_EYE.get(), net.megonha.ucdm.client.PenasydSpellRenderers.Storm::new);
        event.registerEntityRenderer(UCDM.KAKAREKO.get(), KakarekoRenderer::new);
        event.registerEntityRenderer(UCDM.TERROR_TORNADO.get(), TerrorTornadoRenderer::new);
        event.registerEntityRenderer(UCDM.NIGHTMARE_HOLE.get(), net.megonha.ucdm.client.KakarekoSpellRenderers.Hole::new);
        event.registerEntityRenderer(UCDM.TAR_POOL.get(), net.megonha.ucdm.client.KakarekoSpellRenderers.Tar::new);
        event.registerEntityRenderer(UCDM.NIGHTMARE_EYE.get(), net.megonha.ucdm.client.KakarekoSpellRenderers.Eye::new);
        event.registerEntityRenderer(UCDM.CURVED_DAGGER.get(), net.megonha.ucdm.client.KakarekoSpellRenderers.Dagger::new);
        event.registerEntityRenderer(UCDM.DREAM_FRAGMENT.get(), net.megonha.ucdm.client.KakarekoSpellRenderers.Fragment::new);
        event.registerEntityRenderer(UCDM.VANKYU.get(), VankyuRenderer::new);
        event.registerEntityRenderer(UCDM.MOTHOK.get(), net.megonha.ucdm.client.MothokRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.LUSHFIEND.get(), net.megonha.ucdm.client.LushfiendRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.LUSH_HAND.get(), net.megonha.ucdm.client.LushfiendRenderers.Hand::new);
        event.registerEntityRenderer(UCDM.LUSH_VINE.get(), net.megonha.ucdm.client.LushfiendRenderers.Vine::new);
        event.registerEntityRenderer(UCDM.LUSH_ROCK.get(), net.megonha.ucdm.client.LushfiendRenderers.Rock::new);
        event.registerEntityRenderer(UCDM.LUSH_GROWTH.get(), net.megonha.ucdm.client.LushfiendRenderers.Growth::new);
        event.registerEntityRenderer(UCDM.LUSH_WAVE.get(), net.megonha.ucdm.client.LushfiendRenderers.Wave::new);
        event.registerEntityRenderer(UCDM.LUSH_SPORES.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(UCDM.SCATHRAX.get(), net.megonha.ucdm.client.ScathraxRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.BLOOD_HUSK.get(), net.megonha.ucdm.client.ScathraxBlood.Husk::new);
        event.registerEntityRenderer(UCDM.BLOOD_POOL.get(), net.megonha.ucdm.client.ScathraxRenderers.Pool::new);
        event.registerEntityRenderer(UCDM.BLOOD_SPIKE.get(), net.megonha.ucdm.client.ScathraxRenderers.Spike::new);
        event.registerEntityRenderer(UCDM.BLOOD_SPEAR.get(), net.megonha.ucdm.client.ScathraxRenderers.Spear::new);
        event.registerEntityRenderer(UCDM.BLOOD_TENTACLE.get(), net.megonha.ucdm.client.ScathraxRenderers.Tentacle::new);
        event.registerEntityRenderer(UCDM.BLOOD_MAP.get(), net.megonha.ucdm.client.ScathraxSpellRenderers.Map::new);
        event.registerEntityRenderer(UCDM.BLOOD_TIDE.get(), net.megonha.ucdm.client.ScathraxSpellRenderers.Tide::new);
        event.registerEntityRenderer(UCDM.BLOOD_COLUMN.get(), net.megonha.ucdm.client.ScathraxSpellRenderers.Column::new);
        event.registerEntityRenderer(UCDM.BLOOD_BAT.get(), net.megonha.ucdm.client.ScathraxSpellRenderers.Bat::new);
        event.registerEntityRenderer(UCDM.BLOOD_THREAD.get(), net.megonha.ucdm.client.ScathraxSpellRenderers.Thread::new);
        event.registerEntityRenderer(UCDM.SAGEKI.get(), net.megonha.ucdm.client.SagekiRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.AMALGAM.get(), net.megonha.ucdm.client.SagekiRenderers.Amalgam::new);
        event.registerEntityRenderer(UCDM.ROTTEN_TENTACLE.get(), net.megonha.ucdm.client.SagekiRenderers.Tentacle::new);
        event.registerEntityRenderer(UCDM.BONE_SPIKE.get(), net.megonha.ucdm.client.SagekiRenderers.Spike::new);
        event.registerEntityRenderer(UCDM.ELECTRONITE.get(), net.megonha.ucdm.client.ElectroniteRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.NEXUS_DRAKE.get(), net.megonha.ucdm.client.NexusDrakeRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.NEXUS_DRONE.get(), net.megonha.ucdm.client.NexusDrakeRenderers.Drone::new);
        event.registerEntityRenderer(UCDM.ELECTRONITE_ORDNANCE.get(), net.megonha.ucdm.client.ElectroniteRenderers.Ordnance::new);
        event.registerEntityRenderer(UCDM.MOTHOK_SPIKE.get(), net.megonha.ucdm.client.MothokRenderers.Spike::new);
        event.registerEntityRenderer(UCDM.MOTHOK_THORN.get(), net.megonha.ucdm.client.MothokRenderers.Thorn::new);
        event.registerEntityRenderer(UCDM.FROZEN_SHURIKEN.get(), net.megonha.ucdm.client.FrozenShurikenRenderer::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL.get(), net.megonha.ucdm.client.DryoskelRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_VINE.get(), net.megonha.ucdm.client.DryoskelRenderers.Vine::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_GROWTH.get(), net.megonha.ucdm.client.DryoskelRenderers.Growth::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_SWARM.get(), net.megonha.ucdm.client.DryoskelRenderers.Swarm::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_TRUNK.get(), net.megonha.ucdm.client.DryoskelRenderers.Trunk::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_SPORES.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_MARK.get(), net.megonha.ucdm.client.DryoskelSpellRenderers.Mark::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_MAW.get(), net.megonha.ucdm.client.DryoskelSpellRenderers.Maw::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_ROOTS.get(), net.megonha.ucdm.client.DryoskelSpellRenderers.Roots::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_NOOSE.get(), net.megonha.ucdm.client.DryoskelSpellRenderers.Noose::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_GRASS.get(), net.megonha.ucdm.client.DryoskelSpellRenderers.Grass::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_BEAST.get(), net.megonha.ucdm.client.DryoskelSpellRenderers.Beast::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_DECOY.get(), net.megonha.ucdm.client.DryoskelSpellRenderers.Decoy::new);
        event.registerEntityRenderer(UCDM.DRYOSKEL_THORNS.get(), net.megonha.ucdm.client.DryoskelSpellRenderers.Thorns::new);
        event.registerEntityRenderer(UCDM.KING_LURKER.get(), net.megonha.ucdm.client.KingLurkerRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.KING_WORK.get(), net.megonha.ucdm.client.KingLurkerRenderers.Work::new);
        event.registerEntityRenderer(UCDM.KING_BARRIER.get(), net.megonha.ucdm.client.KingLurkerRenderers.Barrier::new);
        event.registerEntityRenderer(UCDM.MEGAHORN.get(), net.megonha.ucdm.client.MegahornRenderers.Body::new);
        event.registerEntityRenderer(UCDM.MEGAHORN_MISSILE.get(), net.megonha.ucdm.client.MegahornRenderers.Fist::new);
        event.registerEntityRenderer(UCDM.XALTHURION.get(), net.megonha.ucdm.client.XalthurionRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.XAL_WORK.get(), net.megonha.ucdm.client.XalthurionRenderers.Work::new);
        event.registerEntityRenderer(UCDM.XAL_AVATAR.get(), net.megonha.ucdm.client.XalthurionRenderers.Avatar::new);
        event.registerEntityRenderer(UCDM.LORD_GOLEM.get(), net.megonha.ucdm.client.LordGolemRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.IDEAL_SPIKE.get(), net.megonha.ucdm.client.LordGolemRenderers.Spike::new);
        event.registerEntityRenderer(UCDM.GOLEM_BOULDER.get(), net.megonha.ucdm.client.LordGolemRenderers.Boulder::new);
        event.registerEntityRenderer(UCDM.SAUROPHAGANAX.get(), net.megonha.ucdm.client.SaurophaganaxRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.SAUROPHAGANAX_FIREBALL.get(), net.megonha.ucdm.client.SaurophaganaxRenderers.Fireball::new);
        event.registerEntityRenderer(UCDM.SCORCHING_SUN.get(), net.megonha.ucdm.client.SaurophaganaxRenderers.Sun::new);
        event.registerEntityRenderer(UCDM.PYROTITAN.get(), net.megonha.ucdm.client.PyrotitanRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.PYROTITAN_PROJECTILE.get(), net.megonha.ucdm.client.PyrotitanRenderers.Projectile::new);
        event.registerEntityRenderer(UCDM.AEROCOLOSSUS.get(), net.megonha.ucdm.client.AerocolossusRenderers.Boss::new);
        event.registerEntityRenderer(UCDM.GOLDEN_FEATHER.get(), net.megonha.ucdm.client.AerocolossusRenderers.Feather::new);
        event.registerEntityRenderer(UCDM.KITE.get(), net.megonha.ucdm.client.AerocolossusRenderers.Kite::new);
        event.registerEntityRenderer(UCDM.AEROCOLOSSUS_TORNADO.get(), net.megonha.ucdm.client.AerocolossusRenderers.Tornado::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.BossUpdate.ROCKET_TYRANT.get(), net.megonha.ucdm.client.RocketTyrantRenderers.Boss::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.BossUpdate.DOPPELGANGER.get(), net.megonha.ucdm.client.RocketTyrantRenderers.Doppelganger::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.BossUpdate.SHADOW_PORTAL.get(), net.megonha.ucdm.client.RocketTyrantRenderers.Portal::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.BossUpdate.GRAVE_HANDS.get(), net.megonha.ucdm.client.RocketSpellRenderers.Hands::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.BossUpdate.BONE_RIB.get(), net.megonha.ucdm.client.RocketSpellRenderers.Rib::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.BossUpdate.NEGATIVE_ORB.get(), net.megonha.ucdm.client.RocketSpellRenderers.Orb::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.BossUpdate.NEGATIVE_PULSE.get(), net.megonha.ucdm.client.RocketSpellRenderers.Pulse::new);
        event.registerEntityRenderer(UCDM.REPOLHISO.get(), net.megonha.ucdm.client.MonsterRenderers.Repolhiso::new);
        event.registerEntityRenderer(UCDM.ABACAXITOS.get(), net.megonha.ucdm.client.MonsterRenderers.Abacaxitos::new);
        event.registerEntityRenderer(UCDM.CHUPACABRA.get(), net.megonha.ucdm.client.ChupacabraRenderer::new);
        event.registerEntityRenderer(UCDM.HARKER.get(), net.megonha.ucdm.client.HarkerRenderer::new);
        event.registerEntityRenderer(UCDM.GRIM_LURKER.get(), net.megonha.ucdm.client.GrimLurkerRenderer::new);
        event.registerEntityRenderer(UCDM.POISON_SPIT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(UCDM.BOGARAS.get(), net.megonha.ucdm.client.BogarasRenderer::new);
        event.registerEntityRenderer(UCDM.KOKO_SEKO.get(), net.megonha.ucdm.client.MonsterRenderers.KokoSeko::new);
        event.registerEntityRenderer(UCDM.JUMPY_LURKER.get(), net.megonha.ucdm.client.JumpyLurkerRenderer::new);
        event.registerEntityRenderer(UCDM.PANCAKE_MONSTER.get(), net.megonha.ucdm.client.MonsterRenderers.Pancake::new);
        event.registerEntityRenderer(UCDM.SUKITO.get(), net.megonha.ucdm.client.SukitoRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate3.ARKARNIS.get(), net.megonha.ucdm.client.ArkarnisRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate3.ARVORIS.get(), net.megonha.ucdm.client.ArvorisRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate3.MM.get(), net.megonha.ucdm.client.Monster3Renderers.Mm::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate3.BANANOSAURUS.get(), net.megonha.ucdm.client.BananosaurusRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate3.TERRASHARK.get(), net.megonha.ucdm.client.TerrasharkRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate3.FLIGHTER.get(), net.megonha.ucdm.client.FlighterRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate4.APPLENITE.get(), net.megonha.ucdm.client.Monster4Renderers.Applenite::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate4.BETERABIX.get(), net.megonha.ucdm.client.Monster4Renderers.Beterabix::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate4.KILLER_KAZUO.get(), context -> new net.megonha.ucdm.client.ApeRenderer<>(context, "killer_kazuo", 1.85F, true));
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate4.GIGA_LURKER.get(), net.megonha.ucdm.client.GigaLurkerRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate4.VENOM_BALL.get(), net.megonha.ucdm.client.VenomRenderers.Ball::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate4.VENOM_POOL.get(), net.megonha.ucdm.client.VenomRenderers.Pool::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate4.VENOM_FLASK_ENTITY.get(), context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 1.1F, false));
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate4.SPEEDON.get(), net.megonha.ucdm.client.SpeedonRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate5.SNAKARROT.get(), net.megonha.ucdm.client.SnakarrotRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate5.PIPIMENTOX.get(), net.megonha.ucdm.client.Monster5Renderers.Pipimentox::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate5.MORANGOCERATOPS.get(), net.megonha.ucdm.client.Monster5Renderers.Morangoceratops::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate6.ANKER.get(), net.megonha.ucdm.client.Monster6Renderers.Anker::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate6.STONESTAKE.get(), net.megonha.ucdm.client.Monster6Renderers.Stonestake::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate6.GRAPPLE_HOOK.get(), net.megonha.ucdm.client.Monster6Renderers.GrappleHook::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.BERINKONG.get(), context -> new net.megonha.ucdm.client.ApeRenderer<>(context, "berinkong", 1.6F, false));
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.BOONGALONG.get(), net.megonha.ucdm.client.BoongalongRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.FIRE_LURKER.get(), net.megonha.ucdm.client.FireLurkerRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.ICE_LURKER.get(), net.megonha.ucdm.client.IceLurkerRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.MEGALORAPTOR.get(), net.megonha.ucdm.client.RaptorRenderer::green);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.ULTRAVENATOR.get(), net.megonha.ucdm.client.RaptorRenderer::red);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX.get(), net.megonha.ucdm.client.SauronyxRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate8.RUSTED.get(), net.megonha.ucdm.client.SauronyxRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate8.NEON_SPIT.get(), net.megonha.ucdm.client.NeonRenderers.Spit::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate8.NEON_PUDDLE.get(), net.megonha.ucdm.client.NeonRenderers.Puddle::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA.get(), net.megonha.ucdm.client.ShogallaRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate8.STEGAS.get(), net.megonha.ucdm.client.Monster8Renderers.Stegas::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS.get(), net.megonha.ucdm.client.UlliemurusRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate8.STEGAS_SPIKE.get(), net.megonha.ucdm.client.Monster8Renderers.Spike::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate11.GIGAHORN.get(), net.megonha.ucdm.client.Monster11Renderers.Gigahorn::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate11.LUSHZARD.get(), net.megonha.ucdm.client.Monster11Renderers.Lushzard::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate11.TATTLETOAD.get(), net.megonha.ucdm.client.TattletoadRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate11.TERRACHIO.get(), net.megonha.ucdm.client.Monster11Renderers.Terrachio::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB.get(), net.megonha.ucdm.client.TurcrabRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate11.MUD_BALL.get(), net.megonha.ucdm.client.Monster11Renderers.MudBall::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA_FIREBALL.get(), net.megonha.ucdm.client.ShogallaFireballRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.MOGGER.get(), net.megonha.ucdm.client.MoggerRenderer::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.ICE_CHUNK.get(), net.megonha.ucdm.client.Monster7Renderers.IceChunk::new);
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.ICE_BOMB_ENTITY.get(), context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 1.1F, false));
        event.registerEntityRenderer(net.megonha.ucdm.entity.MonsterUpdate7.FROST_SNOWBALL.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(UCDM.ICE_CUBE.get(), net.megonha.ucdm.client.SukitoRenderer.IceCube::new);
    }

    private void menus(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(net.megonha.ucdm.tech.TechContent.MACHINE_MENU.get(), net.megonha.ucdm.client.MachineScreen::new);
    }

    /** The terminal's analysis readout sits over the crosshair; the camera flash covers everything. */
    private void guiLayers(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) {
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "terminal_analysis"), net.megonha.ucdm.client.TerminalHud::render);
        event.registerBelowAll(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "nightmare_vision"), net.megonha.ucdm.client.NightmareVision::overlay);
        event.registerBelowAll(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "penasyd_vision"), net.megonha.ucdm.client.PenasydVision::overlay);
        event.registerBelowAll(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "scathrax_vision"), net.megonha.ucdm.client.ScathraxVision::overlay);
        event.registerAboveAll(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "camera_flash"), net.megonha.ucdm.client.TerminalHud::renderFlash);
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.BOSS_OVERLAY,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "computer_gps"), net.megonha.ucdm.client.computer.GpsHud::render);
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.BOSS_OVERLAY,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "monochrome_world"), net.megonha.ucdm.client.MonochromeWorldEffect::hud);
    }

    private void particles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(UCDM.SLEEP_Z.get(), net.megonha.ucdm.client.SleepZParticle.Provider::new);
    }

    /** The rust the Rusted Sword puts on the Iron Golem Zasworder comes out of. */
    private void golemLayer(EntityRenderersEvent.AddLayers event) {
        net.megonha.ucdm.client.FlighterWingsLayer.add(event);
        if (event.getRenderer(net.minecraft.world.entity.EntityType.IRON_GOLEM) instanceof net.minecraft.client.renderer.entity.IronGolemRenderer golem) golem.addLayer(new net.megonha.ucdm.client.RustedGolemLayer(golem));
    }

    private void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(net.megonha.ucdm.client.FlippersModel.LAYER, net.megonha.ucdm.client.FlippersModel::create);
        event.registerLayerDefinition(net.megonha.ucdm.client.LurkerBootsModel.LAYER, net.megonha.ucdm.client.LurkerBootsModel::create);
        event.registerLayerDefinition(net.megonha.ucdm.client.KakarekoPlushRenderer.LAYER, net.megonha.ucdm.client.KakarekoPlushRenderer::createLayer);
        event.registerLayerDefinition(GoldSpearModel.LAYER_LOCATION, GoldSpearModel::createBodyLayer);
        event.registerLayerDefinition(VankyuModel.LAYER_LOCATION, VankyuModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.MothokModel.LAYER_LOCATION, net.megonha.ucdm.client.MothokModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteModel.LAYER_LOCATION, net.megonha.ucdm.client.ElectroniteModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.FloralBombModel.LAYER, net.megonha.ucdm.client.FloralBombModel::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.NexusDrakeModel.LAYER_LOCATION, net.megonha.ucdm.client.NexusDrakeModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.NexusDroneModel.LAYER_LOCATION, net.megonha.ucdm.client.NexusDroneModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.Turret.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.Turret::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.LaserTurret.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.LaserTurret::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.MechArm.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.MechArm::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.Hammer.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.Hammer::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.Saw.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.Saw::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.Scythe.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.Scythe::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.HarpoonGun.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.HarpoonGun::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.HarpoonHead.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.HarpoonHead::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.Grenade.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.Grenade::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.ShockGrenade.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.ShockGrenade::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.Bomb.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.Bomb::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.Missile.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.Missile::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.ElectroniteArsenalModels.Fridge.LAYER, net.megonha.ucdm.client.ElectroniteArsenalModels.Fridge::createLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.MothokRenderers.SpikeModel.LAYER_LOCATION, net.megonha.ucdm.client.MothokRenderers.SpikeModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.MothokRenderers.ThornModel.LAYER_LOCATION, net.megonha.ucdm.client.MothokRenderers.ThornModel::createBodyLayer);
        event.registerLayerDefinition(CryogenicBladeModel.LAYER_LOCATION, CryogenicBladeModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.FrozenShurikenModel.LAYER_LOCATION, net.megonha.ucdm.client.FrozenShurikenModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.LordGolemModel.LAYER_LOCATION, net.megonha.ucdm.client.LordGolemModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.LordGolemRenderers.SpikeModel.LAYER_LOCATION, net.megonha.ucdm.client.LordGolemRenderers.SpikeModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.SaurophaganaxRenderers.BallModel.FIREBALL_LAYER, net.megonha.ucdm.client.SaurophaganaxRenderers.BallModel::fireball);
        event.registerLayerDefinition(net.megonha.ucdm.client.SaurophaganaxRenderers.BallModel.MAGMA_LAYER, net.megonha.ucdm.client.SaurophaganaxRenderers.BallModel::magma);
        event.registerLayerDefinition(net.megonha.ucdm.client.RepolhisoModel.LAYER_LOCATION, net.megonha.ucdm.client.RepolhisoModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.AbacaxitosModel.LAYER_LOCATION, net.megonha.ucdm.client.AbacaxitosModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.KokoSekoModel.LAYER_LOCATION, net.megonha.ucdm.client.KokoSekoModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.PancakeModel.LAYER_LOCATION, net.megonha.ucdm.client.PancakeModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.MmModel.LAYER_LOCATION, net.megonha.ucdm.client.MmModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.AppleniteModel.LAYER_LOCATION, net.megonha.ucdm.client.AppleniteModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.BeterabixModel.LAYER_LOCATION, net.megonha.ucdm.client.BeterabixModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.PipimentoxModel.LAYER_LOCATION, net.megonha.ucdm.client.PipimentoxModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.MorangoceratopsModel.LAYER_LOCATION, net.megonha.ucdm.client.MorangoceratopsModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.StonestakeModel.LAYER_LOCATION, net.megonha.ucdm.client.StonestakeModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.StegasModel.LAYER_LOCATION, net.megonha.ucdm.client.StegasModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.GigahornModel.LAYER_LOCATION, net.megonha.ucdm.client.GigahornModel::createBodyLayer);
        event.registerLayerDefinition(net.megonha.ucdm.client.LushzardModel.LAYER_LOCATION, net.megonha.ucdm.client.LushzardModel::createBodyLayer);
    }
}
