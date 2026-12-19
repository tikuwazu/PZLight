// CPU-only fake dispatch. No Vulkan loader, instance, device or window.
#include "IsoVk.cpp"
#include <cassert>
static int phase,drawn,calls;
static unsigned expected=65;
static void VKAPI_CALL bind(VkCommandBuffer,VkPipelineBindPoint b,VkPipeline){assert(phase==(b==VK_PIPELINE_BIND_POINT_COMPUTE?0:3));}
static void VKAPI_CALL set(VkCommandBuffer,VkPipelineBindPoint,VkPipelineLayout,uint32_t,uint32_t,const VkDescriptorSet*,uint32_t,const uint32_t*){}
static void VKAPI_CALL push(VkCommandBuffer,VkPipelineLayout,VkShaderStageFlags,uint32_t,uint32_t n,const void*){assert(n==72);}
static void VKAPI_CALL dispatch(VkCommandBuffer,uint32_t n,uint32_t,uint32_t){assert(!phase&&n==3);phase=1;}
static void VKAPI_CALL barrier(VkCommandBuffer,VkPipelineStageFlags a,VkPipelineStageFlags b,VkDependencyFlags,uint32_t,const VkMemoryBarrier*,uint32_t n,const VkBufferMemoryBarrier* bar,uint32_t,const VkImageMemoryBarrier*){
    assert(phase==1&&a==VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT&&b==(VK_PIPELINE_STAGE_DRAW_INDIRECT_BIT|VK_PIPELINE_STAGE_VERTEX_SHADER_BIT)&&n==1&&bar->size==expected*16+130*4&&(bar->dstAccessMask&VK_ACCESS_SHADER_READ_BIT));phase=2;
}
static void VKAPI_CALL begin(VkCommandBuffer,const VkRenderPassBeginInfo*,VkSubpassContents){assert(phase==2);phase=3;}
static void VKAPI_CALL vp(VkCommandBuffer,uint32_t,uint32_t,const VkViewport*){}
static void VKAPI_CALL sc(VkCommandBuffer,uint32_t,uint32_t,const VkRect2D*){}
static void VKAPI_CALL draw(VkCommandBuffer,VkBuffer,VkDeviceSize off,uint32_t n,uint32_t stride){
    assert(phase==3&&stride==16&&off==drawn*16&&n<=16);drawn+=n;calls++;
}
static void VKAPI_CALL end(VkCommandBuffer){assert(phase==3&&drawn==expected&&calls==(expected+15)/16);phase=4;}
int main(){
    uint32_t groups[130]{};
    for(int i=0;i<65;i++){groups[2*i]=i*2;groups[2*i+1]=2;}
    assert(!iso_plan(groups,65,129)&&!iso_plan(groups,65,131)&&!iso_plan(nullptr,1,1));
    Iso r{};r.CmdBindPipeline=bind;r.CmdBindDescriptorSets=set;r.CmdPushConstants=push;r.CmdDispatch=dispatch;
    r.CmdPipelineBarrier=barrier;r.CmdBeginRenderPass=begin;r.CmdSetViewport=vp;r.CmdSetScissor=sc;r.CmdDrawIndirect=draw;r.CmdEndRenderPass=end;
    IsoFrame f{};f.groups=65;
    IsoSlot slot{};slot.r=&r;slot.capacity=130;slot.set=(VkDescriptorSet)1;slot.commands=(VkBuffer)1;
    unsigned char memory[20000]{},vertices[130*144]{};
    unsigned char shadow[130*144]{};
    slot.shadow=shadow;slot.data=memory;slot.offset=19000;vertices[3]=123;vertices[sizeof(vertices)-1]=99;
    assert(iso_upload(&slot,(VkCommandBuffer)1,(VkFramebuffer)1,{800,600},&f,16,groups,vertices,131)==0);
    int result=iso_upload(&slot,(VkCommandBuffer)1,(VkFramebuffer)1,{800,600},&f,16,groups,vertices,130);
    assert(std::memcmp(memory,vertices,sizeof vertices)==0);
    assert(std::memcmp(memory+19000,groups,sizeof groups)==0);
    if(result!=1||phase!=4)return 1;
    SharedPass host{};host.extent={800,600};host.fb=(VkFramebuffer)1;
    host.slots[0]=host.slots[1]=&slot;
    float m[17]{};expected=1;
    for(int i=0;i<6;i++){
        phase=drawn=calls=0;
        VkCommandBuffer cmd=(VkCommandBuffer)(uintptr_t)(1+i%2);
        if(i==3)vertices[48*144]++;
        assert(pz_record(&host,cmd,m,vertices,130)==1);
        assert(slot.changed==(i==3?32:0));
        assert(phase==4&&host.owners[i%2]==cmd);
    }
    assert(!pz_record(&host,(VkCommandBuffer)3,m,vertices,130));
    assert(!pz_record(&host,(VkCommandBuffer)1,m,vertices,16385));
    return 0;
}
