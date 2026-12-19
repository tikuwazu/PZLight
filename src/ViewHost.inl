// The GL/Vulkan images and synchronization primitives belong to Viewpoint.
struct SharedPass {
    VkDevice device;
    VkExtent2D extent;
    VkRenderPass pass;
    VkFramebuffer fb;
    VkSampler sampler;
    Iso* iso;
    IsoSlot* slots[2];
    VkCommandBuffer owners[2];
    PFN_vkDestroySampler dropSampler;
    PFN_vkDestroyRenderPass dropPass;
    PFN_vkDestroyFramebuffer dropFrame;
};
API void pz_close(SharedPass* p){
    if(!p)return;
    for(auto slot:p->slots)iso_slot_destroy(slot);
    iso_destroy(p->iso);
    if(p->sampler)p->dropSampler(p->device,p->sampler,nullptr);
    if(p->fb)p->dropFrame(p->device,p->fb,nullptr);
    if(p->pass)p->dropPass(p->device,p->pass,nullptr);
    delete p;
}
static VkResult configure(SharedPass* p,PFN_vkGetDeviceProcAddr lookup,const VkPhysicalDeviceMemoryProperties* mem,
                        VkImageView color,VkImageView source,int filter,int wrap,int alpha){
    auto d=p->device;
#define RESOLVE(x) auto x=reinterpret_cast<PFN_vk##x>(lookup(d,"vk" #x));if(!x)return VK_ERROR_INITIALIZATION_FAILED;
    RESOLVE(CreateRenderPass) RESOLVE(CreateFramebuffer) RESOLVE(CreateSampler)
    RESOLVE(DestroyRenderPass) RESOLVE(DestroyFramebuffer) RESOLVE(DestroySampler)
    p->dropSampler=DestroySampler;p->dropPass=DestroyRenderPass;p->dropFrame=DestroyFramebuffer;
    VkAttachmentDescription a{};
    a.format=VK_FORMAT_R8G8B8A8_UNORM;a.samples=VK_SAMPLE_COUNT_1_BIT;
    a.loadOp=VK_ATTACHMENT_LOAD_OP_LOAD;a.storeOp=VK_ATTACHMENT_STORE_OP_STORE;
    a.stencilLoadOp=VK_ATTACHMENT_LOAD_OP_DONT_CARE;a.stencilStoreOp=VK_ATTACHMENT_STORE_OP_DONT_CARE;
    a.initialLayout=a.finalLayout=VK_IMAGE_LAYOUT_GENERAL;
    VkAttachmentReference ref{0,VK_IMAGE_LAYOUT_GENERAL};
    VkSubpassDescription sub{};sub.pipelineBindPoint=VK_PIPELINE_BIND_POINT_GRAPHICS;
    sub.colorAttachmentCount=1;sub.pColorAttachments=&ref;
    VkRenderPassCreateInfo rc{VK_STRUCTURE_TYPE_RENDER_PASS_CREATE_INFO};
    rc.attachmentCount=1;rc.pAttachments=&a;rc.subpassCount=1;rc.pSubpasses=&sub;
    TRY(CreateRenderPass(d,&rc,nullptr,&p->pass));
    VkFramebufferCreateInfo fc{VK_STRUCTURE_TYPE_FRAMEBUFFER_CREATE_INFO};
    fc.renderPass=p->pass;fc.attachmentCount=1;fc.pAttachments=&color;
    fc.width=p->extent.width;fc.height=p->extent.height;fc.layers=1;
    TRY(CreateFramebuffer(d,&fc,nullptr,&p->fb));
    VkSamplerCreateInfo sc{VK_STRUCTURE_TYPE_SAMPLER_CREATE_INFO};
    sc.magFilter=sc.minFilter=filter?VK_FILTER_LINEAR:VK_FILTER_NEAREST;
    sc.addressModeU=sc.addressModeV=sc.addressModeW=wrap?VK_SAMPLER_ADDRESS_MODE_REPEAT:VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
    TRY(CreateSampler(d,&sc,nullptr,&p->sampler));
    TRY(createPass(lookup,d,p->pass,&p->iso,alpha!=0));
    VkDescriptorImageInfo img{p->sampler,source,VK_IMAGE_LAYOUT_GENERAL};
    for(auto& slot:p->slots)TRY(iso_slot_create(p->iso,mem,&img,16384,&slot));
    return VK_SUCCESS;
}
API SharedPass* pz_open(PFN_vkGetDeviceProcAddr lookup,VkDevice device,const VkPhysicalDeviceMemoryProperties* mem,
                       VkImageView color,VkImageView source,uint32_t w,uint32_t h,int filter,int wrap,int alpha){
    if(!lookup||!device||!mem||!color||!source||!w||!h||w>8192||h>8192)return nullptr;
    auto p=new(std::nothrow) SharedPass{};
    if(!p)return nullptr;
    p->extent={w,h};p->device=device;
    if(configure(p,lookup,mem,color,source,filter,wrap,alpha)!=VK_SUCCESS){pz_close(p);return nullptr;}
    return p;
}
API int pz_record(SharedPass* p,VkCommandBuffer cmd,const float* m,const void* data,uint32_t n){
    if(!p||!cmd||!m||!data||n==0||n>16384)return 0;
    IsoFrame frame{};
    // Shared texture row zero is GL's lower edge. Cancel the standalone viewport flip.
    for(int i=0;i<16;i++)frame.matrix[i]=i%4==1?-m[i]:m[i];
    frame.depth=m[16];frame.groups=1;
    uint32_t span[]={0,n};
    // Viewpoint.begin waits on the fence corresponding to the returned command.
    // The same command alone is allowed to reuse its mapped upload memory.
    int i=0;
    if(p->owners[0]&&p->owners[0]!=cmd)i=1;
    if(p->owners[i]&&p->owners[i]!=cmd)return 0;
    p->owners[i]=cmd;
    return iso_upload(p->slots[i],cmd,p->fb,p->extent,&frame,1,span,data,n);
}