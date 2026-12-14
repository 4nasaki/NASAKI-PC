#include <jni.h>
#include <vulkan/vulkan.h>

#include <sstream>
#include <string>
#include <vector>
#include <algorithm>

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

static std::string vkResultName(VkResult result) {
    switch (result) {
        case VK_SUCCESS: return "VK_SUCCESS";
        case VK_ERROR_INCOMPATIBLE_DRIVER: return "VK_ERROR_INCOMPATIBLE_DRIVER";
        case VK_ERROR_INITIALIZATION_FAILED: return "VK_ERROR_INITIALIZATION_FAILED";
        case VK_ERROR_EXTENSION_NOT_PRESENT: return "VK_ERROR_EXTENSION_NOT_PRESENT";
        default: return "VkResult(" + std::to_string(static_cast<int>(result)) + ")";
    }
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

    uint32_t instanceExtensionCount = 0;
    vkEnumerateInstanceExtensionProperties(nullptr, &instanceExtensionCount, nullptr);
    std::vector<VkExtensionProperties> instanceExtensions(instanceExtensionCount);
    if (instanceExtensionCount > 0) {
        vkEnumerateInstanceExtensionProperties(nullptr, &instanceExtensionCount, instanceExtensions.data());
    }
    const char* properties2Extension = VK_KHR_GET_PHYSICAL_DEVICE_PROPERTIES_2_EXTENSION_NAME;
    const bool hasProperties2Extension = std::any_of(
        instanceExtensions.begin(), instanceExtensions.end(),
        [](const VkExtensionProperties& ext) {
            return std::string(ext.extensionName) == VK_KHR_GET_PHYSICAL_DEVICE_PROPERTIES_2_EXTENSION_NAME;
        });

    VkInstanceCreateInfo createInfo{};
    createInfo.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    createInfo.pApplicationInfo = &appInfo;
    if (hasProperties2Extension) {
        createInfo.enabledExtensionCount = 1;
        createInfo.ppEnabledExtensionNames = &properties2Extension;
    }

    VkInstance instance = VK_NULL_HANDLE;
    VkResult result = vkCreateInstance(&createInfo, nullptr, &instance);
    if (result != VK_SUCCESS) {
        std::string message = "{\\"status\\":\\"INSTANCE_CREATION_FAILED\\",\\"result\\":\\"" +
            jsonEscape(vkResultName(result)) + "\\"}";
        return env->NewStringUTF(message.c_str());
    }

    auto getProperties2 = reinterpret_cast<PFN_vkGetPhysicalDeviceProperties2KHR>(
        vkGetInstanceProcAddr(instance, "vkGetPhysicalDeviceProperties2KHR"));

    uint32_t physicalCount = 0;
    result = vkEnumeratePhysicalDevices(instance, &physicalCount, nullptr);
    if (result != VK_SUCCESS || physicalCount == 0) {
        vkDestroyInstance(instance, nullptr);
        std::string message = "{\\"status\\":\\"NO_VULKAN_PHYSICAL_DEVICE\\",\\"result\\":\\"" +
            jsonEscape(vkResultName(result)) + "\\",\\"physicalDeviceCount\\":" +
            std::to_string(physicalCount) + "}";
        return env->NewStringUTF(message.c_str());
    }

    std::vector<VkPhysicalDevice> devices(physicalCount);
    result = vkEnumeratePhysicalDevices(instance, &physicalCount, devices.data());
    if (result != VK_SUCCESS) {
        vkDestroyInstance(instance, nullptr);
        std::string message = "{\\"status\\":\\"DEVICE_ENUMERATION_FAILED\\",\\"result\\":\\"" +
            jsonEscape(vkResultName(result)) + "\\"}";
        return env->NewStringUTF(message.c_str());
    }

    std::ostringstream out;
    out << "{\\"status\\":\\"OK\\",\\"physicalDeviceCount\\":" << physicalCount
        << ",\\"properties2Available\\":" << (getProperties2 != nullptr ? "true" : "false")
        << ",\\"devices\\":[";
    for (uint32_t i = 0; i < physicalCount; ++i) {
        VkPhysicalDeviceProperties properties{};
        vkGetPhysicalDeviceProperties(devices[i], &properties);

        uint32_t extensionCount = 0;
        vkEnumerateDeviceExtensionProperties(devices[i], nullptr, &extensionCount, nullptr);
        std::vector<VkExtensionProperties> extensions(extensionCount);
        if (extensionCount > 0) {
            vkEnumerateDeviceExtensionProperties(devices[i], nullptr, &extensionCount, extensions.data());
        }
        const bool hasDriverProperties = std::any_of(
            extensions.begin(), extensions.end(),
            [](const VkExtensionProperties& ext) {
                return std::string(ext.extensionName) == VK_KHR_DRIVER_PROPERTIES_EXTENSION_NAME;
            });

        std::string driverName;
        std::string driverInfo;
        int driverId = -1;
#ifdef VK_KHR_driver_properties
        if (getProperties2 != nullptr && hasDriverProperties) {
            VkPhysicalDeviceDriverProperties driver{};
            driver.sType = VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_DRIVER_PROPERTIES;
            VkPhysicalDeviceProperties2 properties2{};
            properties2.sType = VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2;
            properties2.pNext = &driver;
            getProperties2(devices[i], &properties2);
            driverName = driver.driverName;
            driverInfo = driver.driverInfo;
            driverId = static_cast<int>(driver.driverID);
        }
#endif

        uint32_t queueCount = 0;
        vkGetPhysicalDeviceQueueFamilyProperties(devices[i], &queueCount, nullptr);
        std::vector<VkQueueFamilyProperties> queues(queueCount);
        if (queueCount > 0) {
            vkGetPhysicalDeviceQueueFamilyProperties(devices[i], &queueCount, queues.data());
        }

        VkPhysicalDeviceMemoryProperties memory{};
        vkGetPhysicalDeviceMemoryProperties(devices[i], &memory);
        VkDeviceSize totalDeviceLocalHeapBytes = 0;
        for (uint32_t h = 0; h < memory.memoryHeapCount; ++h) {
            if ((memory.memoryHeaps[h].flags & VK_MEMORY_HEAP_DEVICE_LOCAL_BIT) != 0) {
                totalDeviceLocalHeapBytes += memory.memoryHeaps[h].size;
            }
        }

        if (i > 0) out << ",";
        out << "{\\"name\\":\\"" << jsonEscape(properties.deviceName)
            << "\\",\\"vendorId\\":" << properties.vendorID
            << ",\\"deviceId\\":" << properties.deviceID
            << ",\\"apiVersion\\":\\"" << VK_VERSION_MAJOR(properties.apiVersion) << "."
            << VK_VERSION_MINOR(properties.apiVersion) << "."
            << VK_VERSION_PATCH(properties.apiVersion)
            << "\\",\\"driverVersionRaw\\":" << properties.driverVersion
            << ",\\"driverName\\":\\"" << jsonEscape(driverName)
            << "\\",\\"driverInfo\\":\\"" << jsonEscape(driverInfo)
            << "\\",\\"driverId\\":" << driverId
            << ",\\"driverPropertiesAvailable\\":" << (hasDriverProperties ? "true" : "false")
            << ",\\"deviceType\\":" << static_cast<int>(properties.deviceType)
            << ",\\"extensionCount\\":" << extensionCount
            << ",\\"queueFamilyCount\\":" << queueCount
            << ",\\"deviceLocalHeapBytes\\":" << static_cast<unsigned long long>(totalDeviceLocalHeapBytes)
            << ",\\"extensions\\":[";
        for (uint32_t e = 0; e < extensions.size(); ++e) {
            if (e > 0) out << ",";
            out << "\\"" << jsonEscape(extensions[e].extensionName) << "\\"";
        }
        out << "],\\"queues\\":[";
        for (uint32_t q = 0; q < queues.size(); ++q) {
            if (q > 0) out << ",";
            out << "{\\"flags\\":" << queues[q].queueFlags
                << ",\\"count\\":" << queues[q].queueCount << "}";
        }
        out << "]}";
    }
    out << "]}";

    vkDestroyInstance(instance, nullptr);
    const std::string report = out.str();
    return env->NewStringUTF(report.c_str());
}
