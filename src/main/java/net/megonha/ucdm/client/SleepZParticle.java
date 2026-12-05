package net.megonha.ucdm.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A sleepy "Z" that drifts up from a sleeping boss, swaying gently, growing a little and fading out. */
public class SleepZParticle extends TextureSheetParticle {
    private final float startSize, phase;

    protected SleepZParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        lifetime = 50 + random.nextInt(20);
        gravity = 0; hasPhysics = false;
        xd = dx; yd = 0.035 + dy; zd = dz;
        startSize = 0.18F + random.nextFloat() * 0.08F; quadSize = startSize;
        phase = random.nextFloat() * Mth.TWO_PI;
    }
    @Override public void tick() {
        super.tick();
        xd += Mth.sin(age * 0.15F + phase) * 0.0025;   // lazy side-to-side sway
        xd *= 0.96; zd *= 0.96;
        float life = age / (float) lifetime;
        quadSize = startSize * (1 + life * 1.6F);
        alpha = life < 0.75F ? 1 : 1 - (life - 0.75F) / 0.25F;
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return 0xF000F0; }   // stays readable in a dark cave

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public Provider(SpriteSet sprites) { this.sprites = sprites; }
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new SleepZParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
