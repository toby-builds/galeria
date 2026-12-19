# Puerta WebDAV sobre R2 para la galeria

La app habla WebDAV y este Worker lo traduce a objetos del bucket R2 `galeria`.

## Desplegar

1. Crear el bucket: `wrangler r2 bucket create galeria`.
2. `wrangler deploy`.
3. Cargar los secretos: `wrangler secret put DAV_USER` y `wrangler secret put DAV_PASS`.
4. En la app: Ajustes > Nube > Anadir cuenta > WebDAV, con la URL
   `https://galeria-webdav.<subdominio>.workers.dev/dav`, el usuario y la contrasena.

## Lo que soporta

OPTIONS, PROPFIND (Depth 0 y 1), GET y HEAD con rangos, PUT, DELETE (archivo o
carpeta entera), MKCOL, MOVE y PROPPATCH (sin efecto).
