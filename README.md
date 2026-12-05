<p align="center">
  <img src="assets/logo.png" alt="Hitorro Mesh Driver App logo" width="180">
</p>

# Hitorro Mesh Driver App

Spring Boot deployable for the Hitorro Mesh driver — wires MeshDriver + REST API + management UI + auto-configured MeshTransport + ClusterManager into a single fat jar you can drop onto any host, Kubernetes pod, or Orion node.

## Security: API token and debugger

Every endpoint except `GET /actuator/health` (and the static UI shell under `/ui`) requires a shared token;
unauthenticated requests get `401`. The fleet, storage (MinIO) and schedule controllers can start/stop OS
processes and submit pipelines, so do not expose the driver without it.

- Set the token with `hitorro.mesh.security.token` or the env var `HITORRO_MESH_SECURITY_TOKEN`.
- If unset, a random token is generated at startup and logged once at WARN. There is no switch that turns auth off.
- Send it as `Authorization: Bearer <token>`, or as the password of HTTP Basic auth (any user name; browsers
  will show a login prompt for the UI's API calls):

  ```
  HITORRO_MESH_SECURITY_TOKEN=s3cret java -jar hitorro-mesh-driver-app.jar
  curl -H 'Authorization: Bearer s3cret' http://localhost:8085/mesh/fleet/services
  ```

**JDWP.** Child JVMs started by the driver (`POST /mesh/fleet/services/{name}/start`) run *without* a debug
agent. To opt in for local development set `hitorro.fleet.jdwp.enabled=true` (env `HITORRO_FLEET_JDWP_ENABLED=true`);
the agent then binds `127.0.0.1:<debugPort>` only. The generated K8s/Orion manifests contain no debug agent or
debug port; the `cli` launch command (explicit local-debug helper) uses the loopback bind.

**Production.** Always set `HITORRO_MESH_SECURITY_TOKEN` explicitly. A generated token is logged in clear text and
differs per instance, so with several replicas an unset token will not work behind a load balancer.
**Browser UI.** `EventSource` (live sync/query streams) cannot send an `Authorization` header, so the UI relies on the
browser's cached Basic credentials: open any API URL once (or accept the login prompt) and enter any user name plus the token.
