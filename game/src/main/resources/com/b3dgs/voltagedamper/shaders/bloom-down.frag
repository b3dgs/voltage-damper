// Third pass of the bloom: spread from top to bottom.
uniform sampler2D u_source;
uniform vec2 u_sourceSize;
varying vec2 v_texCoord;

vec3 pair(vec2 step)
{
    return texture2D(u_source, v_texCoord + step).rgb + texture2D(u_source, v_texCoord - step).rgb;
}

void main()
{
    vec2 texel = vec2(0.0, 1.0) / u_sourceSize;
    vec3 color = texture2D(u_source, v_texCoord).rgb * 0.227027;
    color += pair(texel * 1.384615) * 0.316216;
    color += pair(texel * 3.230769) * 0.070270;
    gl_FragColor = vec4(color, 1.0);
}
