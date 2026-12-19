#version 450
layout(set=0,binding=1) uniform sampler2D atlas;
layout(location=0) in vec2 uv;
layout(location=1) in vec4 tint;
layout(location=0) out vec4 result;
void main(){vec4 c=texture(atlas,uv)*tint;if(c.a==0.0)discard;result=c;}