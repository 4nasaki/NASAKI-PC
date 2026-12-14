#include <jni.h>
#include <vulkan/vulkan.h>

#include <sstream>
#include <string>
#include <vector>

static std::string jsonEscape(const std::string& value) {
    std::string out;
    for (char c : value) {
        if (c == '"' || c == '\\') out += '\\';
        if (c == '\n') { out += "\\n"; continue; }
        if (c == '\r') { out += "\\r"; continue; }
        out += c;
    }
    return out;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_nasaki_pc_GraphicsProbe_nativeInspect(JNIEnv* env, jclass) {
    VkApplicationInfo appInfo{};
    appInfo.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
    appInfo.pApplicationName = "NASAKI PC Graphics Probe";
    appInfo.applicationVersion = VK_MAKE_VERSION(0, 2, 0);
    appInfo.pEngineName = "NASAKI";
    appInfo.engineVersion = VK_MAKE_VERSION(0, 2, 0);
    appInfo.apiVersion = VK_API_VERSION_1_0;

    VkInstanceCreateInfo createInfo{};
    createInfo.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    createInfo.pApplicationInfo = &appInfo;

    VkInstance instance = VK_NULL_HANDLE;
    VkResult result = vkCreateInstance(&createInfo, nullptr, &instance);
    if (result != VK_SUCCESS) {
        const std::string message =
            std::string(R"({"status":"INSTANCE_CREATION_FAILED","result":)") +
            std::to_string(static_cast<int>(result)) + "}";
        return env->NewStringUTF(message.c_str());
    }

    uint32_t physicalCount = 0;
    result = vkEnumeratePhysicalDevices(instance, &physicalCount, nullptr);
    if (result != VK_SUCCESS || physicalCount == 0) {
        vkDestroyInstance(instance, nullptr);
        const std::string message =
            std::string(R"({"status":"NO_VULKAN_PHYSICAL_DEVICE","result":)") +
            std::to_string(static_cast<int>(result)) +
            R"(,"physicalDeviceCount":)" + std::to_string(physicalCount) + "}";
        return env->NewStringUTF(message.c_str());
    }

    std::vector<VkPhysicalDevice> devices(physicalCount);
    result = vkEnumeratePhysicalDevices(instance, &physicalCount, devices.data());
    if (result != VK_SUCCESS) {
        vkDestroyInstance(instance, nullptr);
        const std::string message =
            std::string(R"({"status":"DEVICE_ENUMERATION_FAILED","result":)") +
            std::to_string(static_cast<int>(result)) + "}";
        return env->NewStringUTF(message.c_str());
    }

    std::ostringstream out;
    out << R"({"status":"OK","physicalDeviceCount":)" << physicalCount
        << R"(,"devices":[)";
    for (uint32_t i = 0; i < physicalCount; ++i) {
        VkPhysicalDeviceProperties properties{};
        vkGetPhysicalDeviceProperties(devices[i], &properties);

        uint32_t extensionCount = 0;
        vkEnumerateDeviceExtensionProperties(devices[i], nullptr, &extensionCount, nullptr);

        uint32_t queueCount = 0;
        vkGetPhysicalDeviceQueueFamilyProperties(devices[i], &queueCount, nullptr);

        VkPhysicalDeviceMemoryProperties memory{};
        vkGetPhysicalDeviceMemoryProperties(devices[i], &memory);
        VkDeviceSize localHeapBytes = 0;
        for (uint32_t h = 0; h < memory.memoryHeapCount; ++h) {
            if ((memory.memoryHeaps[h].flags & VK_MEMORY_HEAP_DEVICE_LOCAL_BIT) != 0) {
                localHeapBytes += memory.memoryHeaps[h].size;
            }
        }

        if (i > 0) out << ",";
        out << R"({"name":")" << jsonEscape(properties.deviceName)
            << R"(","vendorId":)" << properties.vendorID
            << R"(,"deviceId":)" << properties.deviceID
            << R"(,"apiVersion":")" << VK_VERSION_MAJOR(properties.apiVersion) << "."
            << VK_VERSION_MINOR(properties.apiVersion) << "."
            << VK_VERSION_PATCH(properties.apiVersion)
            << R"(","driverVersionRaw":)" << properties.driverVersion
            << R"(,"deviceType":)" << static_cast<int>(properties.deviceType)
            << R"(,"extensionCount":)" << extensionCount
            << R"(,"queueFamilyCount":)" << queueCount
            << R"(,"deviceLocalHeapBytes":)" << static_cast<unsigned long long>(localHeapBytes)
            << "}";
    }
    out << "]}";

    vkDestroyInstance(instance, nullptr);
    const std::string report = out.str();
    return env->NewStringUTF(report.c_str());
}
