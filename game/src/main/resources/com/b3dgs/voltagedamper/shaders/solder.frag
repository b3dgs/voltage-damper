// A component being soldered: the same as Solder.shade. What is not soldered yet is a pale ghost, and the solder glows
// where it has just melted.
vec4 shade(vec2 pixel, vec4 color)
{
    float left = detail(pixel / 64.0).r - progress * 1.15;
    vec3 ghost = vec3(0.25, 0.55, 0.65) * (0.4 + 0.6 * max(color.r, max(color.g, color.b)));
    vec3 molten = mix(vec3(1.0, 0.9, 0.6), vec3(1.0, 0.45, 0.1), clamp(left / 0.15, 0.0, 1.0));
    if (left >= 0.15)
    {
        return vec4(ghost, color.a * 0.35);
    }
    return left > 0.0 ? vec4(molten, color.a) : color;
}
