#version 450
layout(set=0,binding=0,std430) readonly buffer Sprites { uint words[]; };
layout(set=0,binding=3,std430) readonly buffer Commands {uint outWords[];};
layout(push_constant) uniform Frame {mat4 m;float depth;uint count;} frame;
layout(location=0) out vec2 uv;
layout(location=1) out vec4 tint;
void main(){
    const uint order[6]=uint[6](0,1,2,0,2,3);
    uint groups=frame.count&0x7fffffffu;
    if(groups!=frame.count && outWords[4u*groups+uint(gl_InstanceIndex)]!=0u){
        gl_Position=vec4(2,2,0,1);uv=vec2(0);tint=vec4(0);return;
    }
    uint start=uint(gl_InstanceIndex)*36;
    uint flip=uint(words[start+4]!=words[start+22]);
    uint p=start+((order[gl_VertexIndex]+flip)&3u)*9;
    vec2 pos=uintBitsToFloat(uvec2(words[p],words[p+1]));
    vec4 clip=frame.m*vec4(pos,0,1);
    gl_Position=vec4(clip.x,-clip.y,(frame.depth+clip.w)*0.5,clip.w);
    uv=uintBitsToFloat(uvec2(words[p+2],words[p+3]));
    tint=unpackUnorm4x8(words[p+4]);
}
