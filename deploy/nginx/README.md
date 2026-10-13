# Optional reverse proxy

The default stack already works without anything here: the frontend
container serves the SPA and proxies `/api` to the backend, so there is one
origin and no CORS.

Add this layer when you need **TLS termination** and a single public entry
point in front of the stack.

`reverse-proxy.conf.template` uses `${NRP_PUBLIC_HOST}`. Render it with
`envsubst` (the official nginx image does this automatically for files in
`/etc/nginx/templates`):

```yaml
# Append to your compose invocation
services:
  edge:
    image: nginx:1.27-alpine
    environment:
      NRP_PUBLIC_HOST: interviews.example.com
    volumes:
      - ./deploy/nginx/reverse-proxy.conf.template:/etc/nginx/templates/default.conf.template:ro
      - ./certs:/etc/nginx/certs:ro
      - ./certbot-www:/var/www/certbot
    ports:
      - "80:80"
      - "443:443"
    depends_on:
      frontend:
        condition: service_healthy
    networks:
      - nrp-edge
```

Notes:

- HSTS is set here rather than in the frontend container, because only this
  layer knows TLS is actually terminated.
- Do not also publish the frontend's port to the host once this is in front
  of it; that would leave a plaintext bypass.
- Keep `client_max_body_size` at or above the backend's upload limit
  (`NRP_UPLOAD_MAX_FILE_SIZE`), or uploads fail with a confusing `413` from
  the proxy rather than a clear error from the API.
