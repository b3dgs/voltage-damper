// The gloss of the board under the lamp: the same as Gloss.shade. The eye is straight above, so what shines is what
// turns halfway to the lamp; the brighter a pixel, the more it is metal. The places are divided by the height of the
// lamp first: the squares of the pixels of a picture do not fit in the numbers of a small phone.
vec4 shade(vec2 pixel, vec4 color)
{
    vec2 place = (pixel + vec2(reliefX, reliefY)) / vec2(reliefWidth, reliefHeight);
    vec3 relief = normalize(detail(place).rgb * 2.0 - 1.0);
    vec2 away = vec2(lampX - pixel.x, pixel.y - lampY) / lampHeight;
    vec3 ray = normalize(vec3(away, 1.0));
    float shine = max(dot(relief, normalize(ray + vec3(0.0, 0.0, 1.0))), 0.0);
    shine *= shine;
    shine *= shine;
    shine *= shine;
    shine *= shine;
    shine *= shine;
    float metal = max(color.r, max(color.g, color.b));
    return vec4(min(color.rgb + (vec3(0.1) + color.rgb * metal) * shine * strength, vec3(1.0)), color.a);
}
