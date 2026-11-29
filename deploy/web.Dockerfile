# 前端控制台镜像（构建上下文：仓库根目录）
# -------------------------------------------------------------
# 第一阶段：构建镜像，使用 Node 22 构建前端静态资源
FROM node:22-alpine AS build
# 容器内前端工作目录
WORKDIR /src/web
# 先复制依赖清单，利用 Docker 层缓存加速重复构建
COPY web/package.json web/package-lock.json ./
# 按 lock 文件精确安装依赖
RUN npm ci
# 复制前端全部源码
COPY web/ ./
# 产出 dist 静态目录
RUN npm run build

# -------------------------------------------------------------
# 第二阶段：运行镜像，使用 Nginx 托管静态资源并反代 /api/
FROM nginx:1.27-alpine
# 统一时区
ENV TZ=Asia/Shanghai
# 将构建产物复制到 Nginx 默认站点目录
COPY --from=build /src/web/dist /usr/share/nginx/html
# 声明站点端口；具体后端代理规则由挂载的 nginx-*.conf 提供
EXPOSE 80
