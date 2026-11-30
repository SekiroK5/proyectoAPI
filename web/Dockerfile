# Web de Pagora (React + Vite) para Railway.
# Etapa 1: compila la web con la URL de la API (VITE_API_URL se fija al compilar).
FROM node:20-alpine AS compilacion
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
ARG VITE_API_URL
ENV VITE_API_URL=$VITE_API_URL
RUN npm run build

# Etapa 2: sirve los archivos estaticos; las rutas de la app (p. ej. /historial) regresan a index.html.
FROM node:20-alpine
WORKDIR /app
RUN npm install -g serve@14.2.4
COPY --from=compilacion /app/dist ./dist
ENV PORT=8080
EXPOSE 8080
CMD ["sh", "-c", "serve -s dist -l tcp://0.0.0.0:$PORT"]
