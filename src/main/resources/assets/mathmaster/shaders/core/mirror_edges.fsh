#version 150

uniform sampler2D Sampler0;
uniform vec3 Blur;
in vec2 texCoord0;
out vec4 fragColor;

void main() {
    float haze = smoothstep(0.37, 1.06, length(2.0 * texCoord0 - 1.0)) * Blur.z;
    if (haze < 0.005) discard;

    // A short, bilinear Gaussian kernel. The central image and HUD retain native resolution.
    vec2 r = Blur.xy * (0.65 + 0.73 * haze);
    vec2 dx = vec2(r.x, 0.0), dy = vec2(0.0, r.y);
    vec3 c = 4.0 * texture(Sampler0, texCoord0).rgb;
    c += 2.0 * (texture(Sampler0, texCoord0 + dx).rgb + texture(Sampler0, texCoord0 - dx).rgb
              + texture(Sampler0, texCoord0 + dy).rgb + texture(Sampler0, texCoord0 - dy).rgb);
    c += texture(Sampler0, texCoord0 + dx + dy).rgb + texture(Sampler0, texCoord0 - dx - dy).rgb
       + texture(Sampler0, texCoord0 + dx - dy).rgb + texture(Sampler0, texCoord0 - dx + dy).rgb;
    c /= 16.0;
    float silver = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(c, vec3(0.81, 0.91, 1.0) * (0.045 + silver), 0.54 * haze);
    fragColor = vec4(c, haze);
}
