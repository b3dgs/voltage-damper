// First pass of the bloom: a quarter of the frame, with what is bright only.
uniform sampler2D u_source;
uniform vec2 u_sourceSize;
uniform float threshold;
varying vec2 v_texCoord;

vec3 bright(vec2 place)
{
    vec3 color = texture2D(u_source, place).rgb;
    float most = max(color.r, max(color.g, color.b));
    return color * max(most - threshold, 0.0) / max(most, 0.001);
}

void main()
{
    vec2 texel = 1.0 / u_sourceSize;
    gl_FragColor = vec4((bright(v_texCoord + vec2(-texel.x, -texel.y))
                         + bright(v_texCoord + vec2(texel.x, -texel.y))
                         + bright(v_texCoord + vec2(-texel.x, texel.y))
                         + bright(v_texCoord + texel)) * 0.25, 1.0);
}
