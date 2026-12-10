/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.screenoff;

final class UpstreamShaders {
    private static final String COMMON = """
            float sigm(float x, float s) { return 1.0 / (1.0 + exp(-x * s)); }
            float scurve(float v, float s) {
                return (sigm(v - 0.5, s) - 0.5) / (sigm(0.5, s) - 0.5) * 0.5 + 0.5;
            }
            float lvl(float t) { return 1.0 - (0.5 - 0.5 * cos(3.14159265 * t)); }
            """;

    private static final String FADE_FX = """
            vec3 fx(vec2 uv, float t) {
                float oml = 1.0 - lvl(t);
                float cs = cos(3.14159265 * oml);
                float sg = cs < 0.0 ? -1.0 : 1.0;
                float opacity = 1.0 - oml * oml;
                float gamma = (0.5 * sg * cs * cs + 0.5) * 0.9 + 0.1;
                return pow(scr(uv) * opacity, vec3(1.0 / gamma));
            }
            """;

    private static final String CRT_FX = """
            vec3 chan(vec2 uv, float a) {
                vec2 s = vec2((uv.x - 0.5) / (1.0 + a) + 0.5, (uv.y - 0.5) / max(1.0 - a, 0.0001)
                        + 0.5);
                return scr(s) * step(abs(uv.y - 0.5), (1.0 - a) * 0.5);
            }
            vec3 fx(vec2 uv, float t) {
                float T = 1.0 - lvl(t);
                if (T < 0.5) {
                    float st = T * 2.0;
                    float ar = scurve(st, 7.5), ag = scurve(st, 8.0), ab = scurve(st, 8.5);
                    vec3 c = vec3(chan(uv, ar).r, chan(uv, ag).g, chan(uv, ab).b);
                    c += vec3(ag) * step(abs(uv.y - 0.5), (1.0 - ab) * 0.5);
                    return min(c, vec3(1.0));
                }
                float ag = scurve(T * 2.0 - 1.0, 8.0);
                float line = step(abs(uv.y - 0.5) * u_res.y, 0.75) * step(abs(uv.x - 0.5), 1.0
                        - ag);
                return vec3(1.0 - ag * 0.75) * line * step(T, 0.9999);
            }
            """;

    private static final String SCALE_FX = """
            vec3 fx(vec2 uv, float t) {
                float s = max(scurve(lvl(t), 8.0), 0.0001);
                return scr((uv - 0.5) / s + 0.5) * s;
            }
            """;

    private static final String IRIS_FX = """
            vec3 fx(vec2 uv, float t) {
                float feather = max(2.0, min(u_res.x, u_res.y) * 0.03);
                float radius = (0.5 * length(u_res) + feather) * lvl(t);
                float d = length((uv - 0.5) * u_res);
                return scr(uv) * (1.0 - smoothstep(radius - feather, radius, d));
            }
            """;

    private static final String DESATURATE_FX = """
            vec3 fx(vec2 uv, float t) {
                float l = lvl(t);
                vec3 c = scr(uv);
                return mix(vec3(luma(c)), c, smoothstep(0.35, 1.0, l)) * smoothstep(0.0, 0.65, l);
            }
            """;

    private static final String SHUTTER_FX = """
            vec3 fx(vec2 uv, float t) {
                float l = lvl(t);
                float panel = ceil(u_res.y * 0.5 * (1.0 - l)) / u_res.y;
                float open = step(panel, uv.y) * step(uv.y, 1.0 - panel);
                return scr(uv) * (0.6 + 0.4 * l) * open * step(0.0001, l);
            }
            """;

    private static final String BLACKHOLE_FX = """
            vec2 bhAnchor;
            float bhMin;
            vec3 bhSample(vec2 q, float feather) {
                vec2 sn = (bhAnchor + q * bhMin) / u_res;
                vec2 ed = min(sn, 1.0 - sn);
                float me = min(ed.x, ed.y);
                float mask = feather <= 0.0 ? step(0.0, me) : smoothstep(0.0, feather, me);
                return scrc(vec2(sn.x, 1.0 - sn.y)) * mask;
            }
            vec3 fx(vec2 uv, float t0) {
                float t = 1.0 - lvl(t0);
                float collapse = t * (0.65 + 0.35 * t);
                float suction = smoothstep(0.0, 0.75, t);
                float swirl = 0.85 * smoothstep(0.0, 0.85, t);
                float chroma = 0.025 * sin(t * 3.14159265);
                float horizon = 0.045 * smoothstep(0.15, 0.90, t);
                float glow = 0.25 * sin(t * 3.14159265) * smoothstep(0.0, 0.20, t) * (1.0
                        - smoothstep(0.75, 0.96, t));
                float feather = 0.003 * smoothstep(0.0, 0.05, t);
                float brightness = 1.0 - smoothstep(0.68, 0.98, t);
                if (brightness <= 0.0001) return vec3(0.0);

                bhMin = min(u_res.x, u_res.y);
                bhAnchor = vec2(u_anchor.x, 1.0 - u_anchor.y) * u_res;
                float maxR = max(1.0, length(vec2(u_res.x, max(bhAnchor.y, u_res.y - bhAnchor.y)))
                        / bhMin);
                vec2 p = (vec2(uv.x, 1.0 - uv.y) * u_res - bhAnchor) / bhMin;
                float dist = length(p);
                float rn = dist / maxR;
                vec2 q = p * ((1.0 / max(1.0 - collapse, 0.0001)) * (1.0 + 1.15 * suction
                        * exp(-2.2 * rn)));
                q.y *= 1.0 + 0.75 * suction * exp(-2.0 * abs(p.x));
                float ang = swirl * exp(-1.6 * rn);
                q = vec2(q.x * cos(ang) - q.y * sin(ang), q.x * sin(ang) + q.y * cos(ang));
                vec3 c;
                if (chroma > 0.0001) {
                    c.r = bhSample(q * (1.0 - chroma), feather).r;
                    c.g = bhSample(q, feather).g;
                    c.b = bhSample(q * (1.0 + chroma), feather).b;
                } else {
                    c = bhSample(q, feather);
                }
                c *= (horizon <= 0.0 ? 1.0 : smoothstep(0.0, horizon, dist)) * brightness;
                if (glow > 0.0001) {
                    float rd = (dist - horizon * 1.35) / 0.04;
                    c = min(c + vec3(exp(-rd * rd) * glow), vec3(1.0));
                }
                return c;
            }
            """;

    private static final String[] BODIES = {
        FADE_FX, CRT_FX, SCALE_FX, IRIS_FX,
        DESATURATE_FX, SHUTTER_FX, BLACKHOLE_FX
    };

    static final int COUNT = 7;

    private UpstreamShaders() {}

    static String fx(int style) {
        return COMMON + BODIES[style];
    }
}
