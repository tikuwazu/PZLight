// A slot belongs to one in-flight batch. Only reuse after its fence signals.
#include <cstring>
struct IsoSlot {
    Iso* r;
    VkDeviceMemory allocation;
    VkBuffer sprite,ranges,commands;
    VkDescriptorPool pool;
    VkDescriptorSet set;
    unsigned char* data;
    VkDeviceSize offset;
    uint32_t capacity;
    unsigned char* shadow;
    uint32_t valid,changed;
};
API void iso_slot_destroy(IsoSlot* s){
    if(!s)return;
    auto r=s->r;auto d=r->device;
    if(s->pool)r->DestroyDescriptorPool(d,s->pool,nullptr);
    if(s->data)r->UnmapMemory(d,s->allocation);
    for(auto b:{s->sprite,s->ranges,s->commands})if(b)r->DestroyBuffer(d,b,nullptr);
    if(s->allocation)r->FreeMemory(d,s->allocation,nullptr);
    delete[] s->shadow;delete s;
}
static VkResult allocateSlot(IsoSlot* s,const VkPhysicalDeviceMemoryProperties& props,const VkDescriptorImageInfo* img){
    auto r=s->r;auto d=r->device;
    VkBuffer* buffers[]={&s->sprite,&s->ranges,&s->commands};
    VkDeviceSize sizes[]={s->capacity*144ull,s->capacity*8ull,s->capacity*20ull};
    VkDeviceSize offsets[3]{},length=0;uint32_t bits=~0u;
    for(int i=0;i<3;i++){
        VkBufferCreateInfo info{VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO};
        info.size=sizes[i];info.usage=VK_BUFFER_USAGE_STORAGE_BUFFER_BIT;
        if(i==2)info.usage|=VK_BUFFER_USAGE_INDIRECT_BUFFER_BIT;
        TRY(r->CreateBuffer(d,&info,nullptr,buffers[i]));
        VkMemoryRequirements req{};r->GetBufferMemoryRequirements(d,*buffers[i],&req);
        bits&=req.memoryTypeBits;
        offsets[i]=(length+req.alignment-1)&~(req.alignment-1);length=offsets[i]+req.size;
    }
    uint32_t type=0;
    constexpr auto flags=VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT;
    while(type<props.memoryTypeCount&&(!(bits&(1u<<type))||(props.memoryTypes[type].propertyFlags&flags)!=flags))type++;
    if(type>=props.memoryTypeCount)return VK_ERROR_FEATURE_NOT_PRESENT;
    VkMemoryAllocateInfo ai{VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO};ai.allocationSize=length;ai.memoryTypeIndex=type;
    TRY(r->AllocateMemory(d,&ai,nullptr,&s->allocation));
    for(int i=0;i<3;i++)TRY(r->BindBufferMemory(d,*buffers[i],s->allocation,offsets[i]));
    void* ptr=nullptr;TRY(r->MapMemory(d,s->allocation,0,length,0,&ptr));
    s->data=static_cast<unsigned char*>(ptr);s->offset=offsets[1];
    VkDescriptorPoolSize pools[]={{VK_DESCRIPTOR_TYPE_STORAGE_BUFFER,3},{VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER,1}};
    VkDescriptorPoolCreateInfo pc{VK_STRUCTURE_TYPE_DESCRIPTOR_POOL_CREATE_INFO};
    pc.maxSets=1;pc.poolSizeCount=2;pc.pPoolSizes=pools;
    TRY(r->CreateDescriptorPool(d,&pc,nullptr,&s->pool));
    VkDescriptorSetAllocateInfo sa{VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO};
    sa.descriptorPool=s->pool;sa.descriptorSetCount=1;sa.pSetLayouts=&r->descriptors;
    TRY(r->AllocateDescriptorSets(d,&sa,&s->set));
    VkDescriptorBufferInfo bi[3]{};VkWriteDescriptorSet writes[4]{};
    for(int i=0;i<4;i++){
        auto& w=writes[i];w.sType=VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET;
        w.dstSet=s->set;w.dstBinding=i;w.descriptorCount=1;
        if(i==1){w.descriptorType=VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;w.pImageInfo=img;}
        else{
            int j=i==0?0:i-1;bi[j]={*buffers[j],0,sizes[j]};
            w.descriptorType=VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;w.pBufferInfo=&bi[j];
        }
    }
    r->UpdateDescriptorSets(d,4,writes,0,nullptr);
    return VK_SUCCESS;
}
API VkResult iso_slot_create(Iso* r,const VkPhysicalDeviceMemoryProperties* props,const VkDescriptorImageInfo* image,uint32_t capacity,IsoSlot** out){
    if(!r||!props||props->memoryTypeCount>32||!image||!image->sampler||!image->imageView||!out||!capacity||capacity>16384)return VK_ERROR_INITIALIZATION_FAILED;
    *out=nullptr;
    IsoSlot* slot=new(std::nothrow) IsoSlot{};
    if(!slot)return VK_ERROR_OUT_OF_HOST_MEMORY;
    slot->r=r;slot->capacity=capacity;
    auto status=allocateSlot(slot,*props,image);
    if(status!=VK_SUCCESS){iso_slot_destroy(slot);return status;}
    slot->shadow=new(std::nothrow) unsigned char[capacity*144ull];
    *out=slot;return VK_SUCCESS;
}
API int iso_upload(IsoSlot* s,VkCommandBuffer cmd,VkFramebuffer fb,VkExtent2D size,const IsoFrame* frame,uint32_t maxDraws,const uint32_t* ranges,const void* vertices,uint32_t quads){
    if(!s||!frame||!vertices||quads>s->capacity||frame->groups>quads||!iso_plan(ranges,frame->groups,quads))return 0;
    // Slot ownership follows the command-buffer fence. Compare against CPU
    // shadow storage, never read from host-coherent device memory.
    auto src=static_cast<const unsigned char*>(vertices);
    s->changed=0;
    for(uint32_t i=0;i<quads;i+=32){
        uint32_t count=quads-i<32?quads-i:32;
        size_t start=144ull*i,len=144ull*count;
        if(s->shadow&&i+count<=s->valid&&std::memcmp(s->shadow+start,src+start,len)==0)continue;
        std::memcpy(s->data+start,src+start,len);
        if(s->shadow)std::memcpy(s->shadow+start,src+start,len);
        s->changed+=count;
    }
    s->valid=quads;
    std::memcpy(s->data+s->offset,ranges,8ull*frame->groups);
    return recordBatch(s->r,cmd,fb,size,s->set,s->commands,frame,maxDraws,ranges,quads,true);
}
