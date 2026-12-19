#pragma once
#include <vulkan/vulkan_core.h>
#ifdef PZ_ISO_BUILD
#define API extern "C" __declspec(dllexport)
#else
#define API extern "C" __declspec(dllimport)
#endif
struct Iso;
struct IsoSlot;
struct IsoFrame { float matrix[16],depth; uint32_t groups; };
API VkResult iso_create(PFN_vkGetDeviceProcAddr,VkDevice,VkRenderPass,Iso**);
API VkDescriptorSetLayout iso_layout(Iso*);
API int iso_plan(const uint32_t*,uint32_t,uint32_t);
API int iso_record(Iso*,VkCommandBuffer,VkFramebuffer,VkExtent2D,VkDescriptorSet,VkBuffer,const IsoFrame*,uint32_t,const uint32_t*,uint32_t);
API void iso_destroy(Iso*);
API VkResult iso_slot_create(Iso*,const VkPhysicalDeviceMemoryProperties*,const VkDescriptorImageInfo*,uint32_t,IsoSlot**);
API void iso_slot_destroy(IsoSlot*);
API int iso_upload(IsoSlot*,VkCommandBuffer,VkFramebuffer,VkExtent2D,const IsoFrame*,uint32_t,const uint32_t*,const void*,uint32_t);