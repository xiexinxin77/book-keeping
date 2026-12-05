FROM nginx:1.27-alpine

ENV TZ=Asia/Shanghai

# 使用官方 templates 机制，启动时仅将 WEB_PORT / ADMIN_PORT 渲染到 /etc/nginx/conf.d/default.conf
COPY docker/nginx.conf /etc/nginx/templates/default.conf.template
COPY artifacts/web-dist /usr/share/nginx/html/web
COPY artifacts/admin-dist /usr/share/nginx/html/admin
