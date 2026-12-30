#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// The far side, drawn from the same eye: every pixel is the pixel at the same place on the screen.
uniform sampler2D Sampler0;

in vec3 fromEye;

out vec4 fragColor;

void main() {
    vec4 far = texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0);
    // Where nothing was drawn there is sky: haze (ModelOffset) at the horizon, sky colour (ColorModulator) above.
    vec3 sky = mix(ModelOffset, ColorModulator.rgb, clamp(normalize(fromEye).y / 0.75, 0.0, 1.0));
    fragColor = vec4(far.a > 0.3 ? far.rgb : sky, 1.0);
}
