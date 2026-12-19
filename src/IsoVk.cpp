// Embeddable ISO pass. The host owns device, framebuffer, command buffer and all images.
// No Vulkan calls at library load time. This code does not use OpenGL or Mesa.
#define VK_NO_PROTOTYPES
#include <vulkan/vulkan_core.h>
#include "IsoSpv.h"
#include <new>
#define PZ_ISO_BUILD
#include "IsoVk.h"
#include <initializer_list>
#define FN(X) X(CreateBuffer) X(DestroyBuffer) X(GetBufferMemoryRequirements) X(AllocateMemory) X(FreeMemory) X(BindBufferMemory) X(MapMemory) X(UnmapMemory) X(CreateDescriptorPool) X(DestroyDescriptorPool) X(AllocateDescriptorSets) X(UpdateDescriptorSets) X(CreateDescriptorSetLayout) X(CreatePipelineLayout) X(CreateShaderModule) X(CreateComputePipelines) X(CreateGraphicsPipelines) X(DestroyShaderModule) X(DestroyDescriptorSetLayout) X(DestroyPipelineLayout) X(DestroyPipeline) X(CmdBindPipeline) X(CmdBindDescriptorSets) X(CmdPushConstants) X(CmdDispatch) X(CmdPipelineBarrier) X(CmdBeginRenderPass) X(CmdSetViewport) X(CmdSetScissor) X(CmdDrawIndirect) X(CmdEndRenderPass)
struct Iso {
    bool srcAlpha;
    VkDevice device;
    VkRenderPass pass;
    VkDescriptorSetLayout descriptors;
    VkPipelineLayout layout;
    VkPipeline graphics,compute;
#define FIELD(x) PFN_vk##x x;
    FN(FIELD)
};

static_assert(sizeof(IsoFrame)==72);
constexpr auto stages=VK_SHADER_STAGE_COMPUTE_BIT|VK_SHADER_STAGE_VERTEX_BIT;
API void iso_destroy(Iso* r){
    if(!r)return;
    if(r->compute)r->DestroyPipeline(r->device,r->compute,nullptr);
    if(r->graphics)r->DestroyPipeline(r->device,r->graphics,nullptr);
    if(r->layout)r->DestroyPipelineLayout(r->device,r->layout,nullptr);
    if(r->descriptors)r->DestroyDescriptorSetLayout(r->device,r->descriptors,nullptr);
    delete r;
}
API VkDescriptorSetLayout iso_layout(Iso* r){return r?r->descriptors:VK_NULL_HANDLE;}
static VkResult build(Iso* r,VkShaderModule* modules){
    VkDescriptorSetLayoutBinding bindings[]={
        {0,VK_DESCRIPTOR_TYPE_STORAGE_BUFFER,1,stages,nullptr},
        {1,VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER,1,VK_SHADER_STAGE_FRAGMENT_BIT,nullptr},
        {2,VK_DESCRIPTOR_TYPE_STORAGE_BUFFER,1,VK_SHADER_STAGE_COMPUTE_BIT,nullptr},
        {3,VK_DESCRIPTOR_TYPE_STORAGE_BUFFER,1,stages,nullptr}};
    VkDescriptorSetLayoutCreateInfo ds{VK_STRUCTURE_TYPE_DESCRIPTOR_SET_LAYOUT_CREATE_INFO};
    ds.bindingCount=4;ds.pBindings=bindings;
#define TRY(call) do { VkResult e=(call);if(e!=VK_SUCCESS)return e; } while(0)
    TRY(r->CreateDescriptorSetLayout(r->device,&ds,nullptr,&r->descriptors));
    VkPushConstantRange pc{stages,0,sizeof(IsoFrame)};
    VkPipelineLayoutCreateInfo pl{VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO};
    pl.setLayoutCount=1;pl.pSetLayouts=&r->descriptors;pl.pushConstantRangeCount=1;pl.pPushConstantRanges=&pc;
    TRY(r->CreatePipelineLayout(r->device,&pl,nullptr,&r->layout));
    const uint32_t* code[]={vertexCode,fragmentCode,computeCode};
    const size_t sizes[]={sizeof vertexCode,sizeof fragmentCode,sizeof computeCode};
    VkShaderStageFlagBits masks[]={VK_SHADER_STAGE_VERTEX_BIT,VK_SHADER_STAGE_FRAGMENT_BIT,VK_SHADER_STAGE_COMPUTE_BIT};
    VkPipelineShaderStageCreateInfo shaders[3]{};
    for(int i=0;i<3;i++){
        VkShaderModuleCreateInfo sm{VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO};
        sm.codeSize=sizes[i];sm.pCode=code[i];
        TRY(r->CreateShaderModule(r->device,&sm,nullptr,&modules[i]));
        shaders[i].sType=VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
        shaders[i].module=modules[i];shaders[i].pName="main";shaders[i].stage=masks[i];
    }
    VkComputePipelineCreateInfo c{VK_STRUCTURE_TYPE_COMPUTE_PIPELINE_CREATE_INFO};
    c.stage=shaders[2];c.layout=r->layout;
    TRY(r->CreateComputePipelines(r->device,VK_NULL_HANDLE,1,&c,nullptr,&r->compute));
    VkPipelineVertexInputStateCreateInfo vi{VK_STRUCTURE_TYPE_PIPELINE_VERTEX_INPUT_STATE_CREATE_INFO};
    VkPipelineInputAssemblyStateCreateInfo ia{VK_STRUCTURE_TYPE_PIPELINE_INPUT_ASSEMBLY_STATE_CREATE_INFO};
    ia.topology=VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
    VkPipelineViewportStateCreateInfo vp{VK_STRUCTURE_TYPE_PIPELINE_VIEWPORT_STATE_CREATE_INFO};
    vp.viewportCount=vp.scissorCount=1;
    VkPipelineRasterizationStateCreateInfo rs{VK_STRUCTURE_TYPE_PIPELINE_RASTERIZATION_STATE_CREATE_INFO};
    rs.polygonMode=VK_POLYGON_MODE_FILL;rs.lineWidth=1;rs.cullMode=VK_CULL_MODE_NONE;
    VkPipelineMultisampleStateCreateInfo ms{VK_STRUCTURE_TYPE_PIPELINE_MULTISAMPLE_STATE_CREATE_INFO};
    ms.rasterizationSamples=VK_SAMPLE_COUNT_1_BIT;
    VkPipelineColorBlendAttachmentState blend{};
    blend.blendEnable=1;blend.srcColorBlendFactor=VK_BLEND_FACTOR_SRC_ALPHA;
    blend.dstColorBlendFactor=blend.dstAlphaBlendFactor=VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA;
    blend.srcAlphaBlendFactor=r->srcAlpha?VK_BLEND_FACTOR_SRC_ALPHA:VK_BLEND_FACTOR_ONE;blend.colorWriteMask=15;
    VkPipelineColorBlendStateCreateInfo cb{VK_STRUCTURE_TYPE_PIPELINE_COLOR_BLEND_STATE_CREATE_INFO};
    cb.attachmentCount=1;cb.pAttachments=&blend;
    VkDynamicState states[]={VK_DYNAMIC_STATE_VIEWPORT,VK_DYNAMIC_STATE_SCISSOR};
    VkPipelineDynamicStateCreateInfo dyn{VK_STRUCTURE_TYPE_PIPELINE_DYNAMIC_STATE_CREATE_INFO};
    dyn.dynamicStateCount=2;dyn.pDynamicStates=states;
    VkGraphicsPipelineCreateInfo g{VK_STRUCTURE_TYPE_GRAPHICS_PIPELINE_CREATE_INFO};
    g.stageCount=2;g.pStages=shaders;g.layout=r->layout;g.renderPass=r->pass;g.pVertexInputState=&vi;
    g.pInputAssemblyState=&ia;g.pViewportState=&vp;g.pRasterizationState=&rs;
    g.pMultisampleState=&ms;g.pColorBlendState=&cb;g.pDynamicState=&dyn;
    return r->CreateGraphicsPipelines(r->device,VK_NULL_HANDLE,1,&g,nullptr,&r->graphics);
}
static VkResult createPass(PFN_vkGetDeviceProcAddr lookup,VkDevice d,VkRenderPass pass,Iso** out,bool srcAlpha){
    if(!out||!d||!pass||!lookup)return VK_ERROR_INITIALIZATION_FAILED;
    *out=nullptr;
    Iso* r=new(std::nothrow) Iso{};
    if(!r)return VK_ERROR_OUT_OF_HOST_MEMORY;
    r->device=d;r->pass=pass;r->srcAlpha=srcAlpha;
#define LOAD(x) r->x=reinterpret_cast<PFN_vk##x>(lookup(d,"vk" #x));if(!r->x){delete r;return VK_ERROR_INITIALIZATION_FAILED;}
    FN(LOAD)
    VkShaderModule m[3]{};
    VkResult result=build(r,m);
    for(auto v:m)if(v)r->DestroyShaderModule(d,v,nullptr);
    if(result!=VK_SUCCESS){iso_destroy(r);return result;}
    *out=r;return VK_SUCCESS;
}
// Only contiguous, nonempty ranges within a single atlas/state batch.
API int iso_plan(const uint32_t* ranges,uint32_t groups,uint32_t quads){
    if(!ranges||!groups||groups>65535||quads>16384)return 0;
    uint32_t next=0;
    for(uint32_t i=0;i<groups;i++){
        uint32_t n=ranges[i*2+1];
        if(ranges[i*2]!=next||!n||n>quads-next)return 0;
        next+=n;
    }
    return next==quads;
}
// Caller provides the same validated ranges in binding 2 and commands at binding 3, offset zero.
static int recordBatch(Iso* r,VkCommandBuffer cmd,VkFramebuffer target,VkExtent2D size,
                   VkDescriptorSet set,VkBuffer commands,const IsoFrame* f,uint32_t maxDraws,
                   const uint32_t* ranges,uint32_t quads,bool visibility){
    if(!r||!cmd||!target||!size.width||!size.height||!set||!commands||!f||!maxDraws||
       !iso_plan(ranges,f->groups,quads))return 0;
    r->CmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,r->compute);
    r->CmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,r->layout,0,1,&set,0,nullptr);
    IsoFrame pc=*f;
    if(visibility)pc.groups|=0x80000000u;
    r->CmdPushConstants(cmd,r->layout,stages,0,sizeof pc,&pc);
    r->CmdDispatch(cmd,((visibility?quads:f->groups)+63)/64,1,1);
    VkBufferMemoryBarrier bar{VK_STRUCTURE_TYPE_BUFFER_MEMORY_BARRIER};
    bar.srcAccessMask=VK_ACCESS_SHADER_WRITE_BIT;bar.dstAccessMask=VK_ACCESS_INDIRECT_COMMAND_READ_BIT;
    bar.srcQueueFamilyIndex=bar.dstQueueFamilyIndex=VK_QUEUE_FAMILY_IGNORED;
    bar.buffer=commands;bar.size=VkDeviceSize(f->groups)*16;
    VkPipelineStageFlags consumers=VK_PIPELINE_STAGE_DRAW_INDIRECT_BIT;
    if(visibility){bar.size+=quads*4ull;bar.dstAccessMask|=VK_ACCESS_SHADER_READ_BIT;consumers|=VK_PIPELINE_STAGE_VERTEX_SHADER_BIT;}
    r->CmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,consumers,0,0,nullptr,1,&bar,0,nullptr);
    VkRenderPassBeginInfo info{VK_STRUCTURE_TYPE_RENDER_PASS_BEGIN_INFO};
    info.renderPass=r->pass;info.framebuffer=target;info.renderArea.extent=size;
    r->CmdBeginRenderPass(cmd,&info,VK_SUBPASS_CONTENTS_INLINE);
    VkViewport vp{0,0,float(size.width),float(size.height),0,1};
    r->CmdSetViewport(cmd,0,1,&vp);r->CmdSetScissor(cmd,0,1,&info.renderArea);
    r->CmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,r->graphics);
    r->CmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,r->layout,0,1,&set,0,nullptr);
    for(uint32_t i=0;i<f->groups;){
        uint32_t n=f->groups-i;if(n>maxDraws)n=maxDraws;
        r->CmdDrawIndirect(cmd,commands,VkDeviceSize(i)*16,n,16);i+=n;
    }
    r->CmdEndRenderPass(cmd);return 1;
}
API int iso_record(Iso* r,VkCommandBuffer cmd,VkFramebuffer target,VkExtent2D size,
                   VkDescriptorSet set,VkBuffer commands,const IsoFrame* f,uint32_t maxDraws,
                   const uint32_t* ranges,uint32_t quads){
    return recordBatch(r,cmd,target,size,set,commands,f,maxDraws,ranges,quads,false);
}
API VkResult iso_create(PFN_vkGetDeviceProcAddr lookup,VkDevice d,VkRenderPass pass,Iso** out){
    return createPass(lookup,d,pass,out,false);
}
#include "Upload.inl"
#include "ViewHost.inl"
