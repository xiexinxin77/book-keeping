FROM nginx:1.27-alpine

ENV TZ=Asia/Shanghai

COPY docker/nginx.conf /etc/nginx/conf.d/default.conf
COPY artifacts/web-dist /usr/share/nginx/html/web
COPY artifacts/admin-dist /usr/share/nginx/html/admin

EXPOSE 80 8081
