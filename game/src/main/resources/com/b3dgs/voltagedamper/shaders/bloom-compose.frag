// Last pass of the bloom: the glow over the frame, its corners darker, and the picture that tears while a surge lasts.
uniform sampler2D u_source;
uniform sampler2D u_original;
uniform float glow;
uniform float corners;
uniform float surge;
varying vec2 v_texCoord;

void main()
{
    vec2 place = v_texCoord;
    place.x += sin(place.y * 90.0 + surge * 25.0) * surge * 0.004;
    vec2 split = vec2(surge * 0.005, 0.0);
    vec3 color = vec3(texture2D(u_original, place + split).r, texture2D(u_original, place).g,
                      texture2D(u_original, place - split).b);
    vec3 light = min(texture2D(u_source, v_texCoord).rgb * glow, vec3(1.0));
    color += light * (1.0 - color);
    vec2 away = v_texCoord - 0.5;
    gl_FragColor = vec4(color * (1.0 - corners * dot(away, away)), 1.0);
}
