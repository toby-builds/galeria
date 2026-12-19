/**
 * Puerta WebDAV sobre R2 para la galeria de Toby.
 *
 * La app (ReFra) habla WebDAV: PROPFIND para listar, MKCOL para crear carpetas,
 * PUT para subir, GET/HEAD para bajar, DELETE para borrar, MOVE para mover y
 * PROPPATCH que se acepta sin hacer nada. Aqui se traduce todo a objetos de R2.
 *
 * Autenticacion: Basic, con usuario y contrasena en los secretos del Worker
 * (DAV_USER y DAV_PASS). Sin ellos no responde nada.
 */

const PREFIX = "/dav";

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    // Descargas publicas de la app: /apk/<archivo>. No pide contrasena porque es
    // solo el instalador de la galeria, y sirve para pasarselo a Toby con un enlace fijo.
    if (url.pathname.startsWith("/apk/")) {
      return await serveApk(request, env, url.pathname.slice("/apk/".length));
    }

    if (!url.pathname.startsWith(PREFIX)) {
      return new Response("Not found", { status: 404 });
    }
    const auth = checkAuth(request, env);
    if (auth !== true) return auth;

    const path = decodeURIComponent(url.pathname.slice(PREFIX.length)) || "/";
    const method = request.method.toUpperCase();

    try {
      switch (method) {
        case "OPTIONS":
          return optionsResponse();
        case "PROPFIND":
          return await propfind(request, env, path);
        case "GET":
        case "HEAD":
          return await getObject(request, env, path, method === "HEAD");
        case "PUT":
          return await putObject(request, env, path);
        case "DELETE":
          return await deleteObject(env, path);
        case "MKCOL":
          return await makeCollection(env, path);
        case "MOVE":
          return await moveObject(request, env, path);
        case "PROPPATCH":
          return multistatus([proppatchResponse(path)]);
        default:
          return new Response("Method not allowed", { status: 405, headers: { Allow: ALLOW } });
      }
    } catch (e) {
      return new Response("Error: " + (e && e.message ? e.message : String(e)), { status: 500 });
    }
  },
};

const ALLOW = "OPTIONS, GET, HEAD, PUT, DELETE, PROPFIND, MKCOL, MOVE, PROPPATCH";

function checkAuth(request, env) {
  const header = request.headers.get("Authorization") || "";
  if (!header.startsWith("Basic ")) {
    return new Response("Authentication required", {
      status: 401,
      headers: { "WWW-Authenticate": 'Basic realm="galeria", charset="UTF-8"' },
    });
  }
  let decoded = "";
  try {
    decoded = atob(header.slice(6));
  } catch {
    return new Response("Bad credentials", { status: 401 });
  }
  const sep = decoded.indexOf(":");
  const user = decoded.slice(0, sep);
  const pass = decoded.slice(sep + 1);
  if (user !== env.DAV_USER || pass !== env.DAV_PASS) {
    return new Response("Authentication required", {
      status: 401,
      headers: { "WWW-Authenticate": 'Basic realm="galeria", charset="UTF-8"' },
    });
  }
  return true;
}

function optionsResponse() {
  return new Response(null, {
    status: 200,
    headers: {
      DAV: "1, 2",
      Allow: ALLOW,
      "MS-Author-Via": "DAV",
      "Content-Length": "0",
    },
  });
}

function keyFor(path) {
  const clean = path.replace(/^\/+/, "");
  return clean;
}

function hrefFor(key) {
  return PREFIX + "/" + key.split("/").map(encodeURIComponent).join("/");
}

async function propfind(request, env, path) {
  const depth = (request.headers.get("Depth") || "1").toLowerCase();
  if (depth === "infinity") {
    return new Response("Depth infinity no soportado", { status: 403 });
  }
  const key = keyFor(path);
  const isCollection = path.endsWith("/") || key === "";

  const responses = [];

  if (key === "" || isCollection) {
    // La coleccion misma
    responses.push(collectionResponse(key));
    if (depth === "1") {
      const listing = await env.BUCKET.list({ prefix: key, delimiter: "/" });
      for (const p of listing.delimitedPrefixes || []) {
        responses.push(collectionResponse(p));
      }
      for (const o of listing.objects || []) {
        if (o.key === key) continue;
        responses.push(fileResponse(o));
      }
    }
    return multistatus(responses);
  }

  const head = await env.BUCKET.head(key);
  if (!head) {
    // Puede ser una coleccion sin marca explicita
    const listing = await env.BUCKET.list({ prefix: key + "/", delimiter: "/", limit: 1 });
    const empty = !(listing.objects && listing.objects.length) && !(listing.delimitedPrefixes && listing.delimitedPrefixes.length);
    if (empty) return new Response("Not found", { status: 404 });
    responses.push(collectionResponse(key + "/"));
    if (depth === "1") {
      for (const p of listing.delimitedPrefixes || []) responses.push(collectionResponse(p));
      for (const o of listing.objects || []) responses.push(fileResponse(o));
    }
    return multistatus(responses);
  }
  responses.push(fileResponse({ key, size: head.size, uploaded: head.uploaded, httpMetadata: head.httpMetadata }));
  return multistatus(responses);
}

function collectionResponse(key) {
  const withSlash = key === "" ? "" : key.endsWith("/") ? key : key + "/";
  return `<d:response>
  <d:href>${xml(hrefFor(withSlash))}</d:href>
  <d:propstat>
    <d:prop>
      <d:displayname>${xml(withSlash.split("/").filter(Boolean).pop() || "galeria")}</d:displayname>
      <d:resourcetype><d:collection/></d:resourcetype>
      <d:getlastmodified>${new Date().toUTCString()}</d:getlastmodified>
      <d:supportedlock/><d:lockdiscovery/>
    </d:prop>
    <d:status>HTTP/1.1 200 OK</d:status>
  </d:propstat>
</d:response>`;
}

function fileResponse(o) {
  const name = o.key.split("/").pop();
  const mtime = o.uploaded ? new Date(o.uploaded).toUTCString() : new Date().toUTCString();
  const type = (o.httpMetadata && o.httpMetadata.contentType) || guessType(name);
  return `<d:response>
  <d:href>${xml(hrefFor(o.key))}</d:href>
  <d:propstat>
    <d:prop>
      <d:displayname>${xml(name)}</d:displayname>
      <d:resourcetype/>
      <d:getcontentlength>${o.size}</d:getcontentlength>
      <d:getcontenttype>${xml(type)}</d:getcontenttype>
      <d:getlastmodified>${mtime}</d:getlastmodified>
      <d:creationdate>${o.uploaded ? new Date(o.uploaded).toISOString() : new Date().toISOString()}</d:creationdate>
    </d:prop>
    <d:status>HTTP/1.1 200 OK</d:status>
  </d:propstat>
</d:response>`;
}

function proppatchResponse(key) {
  return `<d:response>
  <d:href>${xml(hrefFor(key))}</d:href>
  <d:propstat>
    <d:prop/>
    <d:status>HTTP/1.1 200 OK</d:status>
  </d:propstat>
</d:response>`;
}

function multistatus(responses) {
  const body = `<?xml version="1.0" encoding="utf-8"?>
<d:multistatus xmlns:d="DAV:">
${responses.join("\n")}
</d:multistatus>`;
  return new Response(body, {
    status: 207,
    headers: { "Content-Type": "application/xml; charset=utf-8" },
  });
}

async function getObject(request, env, path, headOnly) {
  const key = keyFor(path);
  const range = request.headers.get("Range") || undefined;
  const obj = await env.BUCKET.get(key, range ? { range } : undefined);
  if (!obj) return new Response("Not found", { status: 404 });
  const headers = new Headers();
  obj.writeHttpMetadata(headers);
  headers.set("ETag", obj.httpEtag);
  headers.set("Accept-Ranges", "bytes");
  if (obj.range) {
    const start = obj.range.offset || 0;
    const end = start + (obj.range.length || 0) - 1;
    headers.set("Content-Range", `bytes ${start}-${end}/${obj.size}`);
  }
  if (headOnly) {
    headers.set("Content-Length", String(obj.size));
    return new Response(null, { status: 200, headers });
  }
  return new Response(obj.body, { status: obj.range ? 206 : 200, headers });
}

async function putObject(request, env, path) {
  const key = keyFor(path);
  if (!key) return new Response("Bad path", { status: 400 });
  const type = request.headers.get("Content-Type") || guessType(key);
  const existing = await env.BUCKET.head(key);
  await env.BUCKET.put(key, request.body, {
    httpMetadata: { contentType: type },
  });
  return new Response(null, { status: existing ? 204 : 201 });
}

async function makeCollection(env, path) {
  const key = keyFor(path).replace(/\/*$/, "/");
  const existing = await env.BUCKET.head(key);
  if (existing) return new Response("Already exists", { status: 405 });
  await env.BUCKET.put(key, new Uint8Array(0), { httpMetadata: { contentType: "application/x-directory" } });
  return new Response(null, { status: 201 });
}

async function deleteObject(env, path) {
  const key = keyFor(path);
  const head = await env.BUCKET.head(key);
  if (head) {
    await env.BUCKET.delete(key);
    return new Response(null, { status: 204 });
  }
  // Coleccion: borrar todo lo que cuelga
  const prefix = key.endsWith("/") ? key : key + "/";
  let cursor;
  let deleted = 0;
  do {
    const listing = await env.BUCKET.list({ prefix, cursor });
    const keys = (listing.objects || []).map((o) => o.key);
    if (keys.length) {
      await env.BUCKET.delete(keys);
      deleted += keys.length;
    }
    cursor = listing.truncated ? listing.cursor : undefined;
  } while (cursor);
  if (deleted === 0) return new Response("Not found", { status: 404 });
  return new Response(null, { status: 204 });
}

async function moveObject(request, env, path) {
  const from = keyFor(path);
  const destination = request.headers.get("Destination");
  if (!destination) return new Response("Destination required", { status: 400 });
  const destUrl = new URL(destination, request.url);
  const to = keyFor(decodeURIComponent(destUrl.pathname.slice(PREFIX.length)));
  const obj = await env.BUCKET.get(from);
  if (!obj) return new Response("Not found", { status: 404 });
  const headers = new Headers();
  obj.writeHttpMetadata(headers);
  await env.BUCKET.put(to, obj.body, {
    httpMetadata: { contentType: headers.get("Content-Type") || guessType(to) },
  });
  await env.BUCKET.delete(from);
  return new Response(null, { status: 201 });
}

function guessType(name) {
  const ext = (name.split(".").pop() || "").toLowerCase();
  const map = {
    jpg: "image/jpeg",
    jpeg: "image/jpeg",
    png: "image/png",
    webp: "image/webp",
    gif: "image/gif",
    heic: "image/heic",
    heif: "image/heif",
    mp4: "video/mp4",
    mov: "video/quicktime",
    mkv: "video/x-matroska",
    avif: "image/avif",
    dng: "image/x-adobe-dng",
  };
  return map[ext] || "application/octet-stream";
}

function xml(s) {
  return String(s)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

/** Sirve el instalador guardado en R2 bajo la carpeta apk/. */
async function serveApk(request, env, nombre) {
  if (!nombre || nombre.includes("/")) {
    return new Response("Not found", { status: 404 });
  }
  const obj = await env.BUCKET.get(`apk/${nombre}`);
  if (!obj) return new Response("Not found", { status: 404 });
  const headers = new Headers();
  headers.set("Content-Type", "application/vnd.android.package-archive");
  headers.set("Content-Disposition", `attachment; filename="${nombre}"`);
  headers.set("Content-Length", String(obj.size));
  headers.set("Cache-Control", "public, max-age=300");
  headers.set("ETag", obj.httpEtag);
  if (request.method === "HEAD") return new Response(null, { status: 200, headers });
  return new Response(obj.body, { status: 200, headers });
}
