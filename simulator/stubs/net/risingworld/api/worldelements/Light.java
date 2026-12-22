package net.risingworld.api.worldelements;
public class Light extends GameObject {
    public enum Type { Point, Spot }
    public float intensity, range; public int color; public Type type;
    public Light(Type t) { type = t; }
    public Light(Type t, float intensity, float range, int color) { type = t; this.intensity = intensity; this.range = range; this.color = color; }
    public void setIntensity(float i) { intensity = i; }
    public void setRange(float r) { range = r; } public float radius; public void setRadius(float r) { radius = r; }
    public boolean shadows; public void setShadowsEnabled(boolean b) { shadows = b; }
    public void setShadowsMapResolution(int r) { }
    public float spotAngle; public void setSpotAngle(float a) { spotAngle = a; }
    public void setSpotInnerAngle(float a) { }
    public boolean volumetrics; public void setVolumetrics(boolean b) { volumetrics = b; } public void setVolumetricsIntensity(float v) { }
    public void setColor(int c) { color = c; }
    public float cr = 1, cg = 1, cb = 1; public void setColor(float r, float g, float b, float a) { cr = r; cg = g; cb = b; }
}
