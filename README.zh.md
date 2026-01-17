# Librarian - Minecraft 模组依赖管理器

[![GitHub license](https://img.shields.io/github/license/MindScrath/librarian)](https://github.com/MindScrath/librarian/blob/master/LICENSE)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/top.wmsnp.librarian)](https://plugins.gradle.org/plugin/top.wmsnp.librarian)

Librarian 是一个 Gradle 插件，专为 Minecraft 模组开发设计，用于简化依赖管理，特别专注于 NeoForge 和 Modrinth 集成。

## 功能特点

- **自动加载器版本解析**：自动为你的 Minecraft 版本确定正确的 NeoForge 版本
- **模组依赖管理**：轻松添加 Modrinth 或其他更多 Maven 仓库模组作为依赖，并自动解析版本
- **缓存系统**：缓存已解析的版本以提高构建性能
- **简单的 DSL**：用于配置模组和依赖的直观领域特定语言
- **NeoForge 集成**：与 NeoForge 模组开发设置无缝协作，支持客户端或服务端单独配置加载的模组

## 快速开始

前置插件：

- [NeoForge ModDevGradle 插件](https://github.com/neoforged/ModDevGradle)

在 `build.gradle` 或 `build.gradle.kts` 中添加：

```groovy
plugins {
    id("top.wmsnp.librarian") version "0.1.0"
}
```

在你的 `gradle.properties` 文件中，指定 Minecraft 版本：

```properties
minecraft_version=1.21.11
```

## 使用方法

### 添加模组

Librarian 的主要功能是能够轻松添加 Modrinth 和其他平台的模组作为依赖：

```groovy
// 基本用法 - 添加 Modrinth 模组到 localRuntime 配置
librarian {
    mod("jei")
    mod("create")
}
```

### 将模组添加到多个配置

```groovy
librarian {
    mod("jei", "compileOnly", "clientRuntimeOnly")
}
```

### 指定自定义版本

```groovy
librarian {
    mod("jei") { version = "27.4.0.15" }
}
```

### 使用自定义解析器

Librarian 允许你创建自定义解析器，用于从任何 Maven 仓库添加模组依赖。以下是一个完整的自定义解析器配置示例：

```groovy
librarian {
    // 添加自定义解析器
    resolver("jei", "https://maven.blamejared.com/", "mezz.jei"){
        // 配置工件名称构建方式
        artifact = { slug, mc, ld -> "${slug}-${mc}-${ld}" }
    }
    
    // 使用自定义解析器
    mod("jei") { resolver = "jei" }
}
```

1. **基本参数**：
   - `name`: 解析器的唯一标识符，用于在 `mod` 配置中引用
   - `baseUrl`: Maven 仓库的基础 URL
   - `group`: （可选）模组的 Maven 组 ID，如果不提供，则需要在 artifact 函数中处理

2. **`artifact` 函数**：
   - 用于构建工件名称
   - 接收三个参数：模组的 slug、Minecraft 版本和加载器类型
   - 应返回完整的工件名称

3. **`versionFilter` 函数**：
   - 用于从仓库返回的版本列表中选择合适的版本
   - 接收三个参数：可用版本列表、Minecraft 版本和加载器类型
   - 应返回选择的版本号或 `null`（如果没有合适的版本）

4. **`notation` 函数**：
   - 用于构建 Gradle 依赖表示法
   - 接收三个参数：组 ID、工件名称和版本号
   - 应返回标准的 Gradle 依赖表示法（如 `group:artifact:version`）

5. **`metadataUrl` 函数**：
   - 用于构建用于获取版本信息的元数据 URL
   - 接收两个参数：组 ID 和工件名称
   - 应返回指向 Maven 元数据 XML 文件的完整 URL

### NeoForge 集成

Librarian 自动与 NeoForge 的模组开发工具集成。它：

1. 为你的 Minecraft 版本解析正确的 NeoForge 版本: 可使用 `librarian.loaderVersion` 替代在 `gradle.properties` 中硬编码的 `neo_version`
2. 设置 NeoForge 扩展配置
3. 为 NeoForge 开发配置运行配置

## 可用解析器

- **modrinth**：Modrinth 模组的默认解析器
- **自定义解析器**：为其他模组平台创建你自己的解析器

## 许可证

Librarian 采用 [MIT 许可证](LICENSE) 授权。