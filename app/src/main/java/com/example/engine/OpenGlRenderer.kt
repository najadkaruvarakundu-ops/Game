package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.BuiltHouseTier
import com.example.data.HatStyle
import com.example.data.VehicleModelKey
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private class MeshGeometry(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / 6 // x, y, z, nx, ny, nz
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }
}

class OpenGlRenderer(
    private val worldState: GameWorldState
) : GLSurfaceView.Renderer {

    private var program = 0
    private var uMvpHandle = 0
    private var uModelHandle = 0
    private var uColorHandle = 0
    private var uSunDirHandle = 0
    private var uSunColorHandle = 0
    private var uAmbientHandle = 0
    private var uFogColorHandle = 0
    private var uFogDensityHandle = 0
    private var uEmissiveHandle = 0
    private var aPosHandle = 0
    private var aNormalHandle = 0

    private lateinit var cubeMesh: MeshGeometry
    private lateinit var roofMesh: MeshGeometry
    private lateinit var coneMesh: MeshGeometry
    private lateinit var cylinderMesh: MeshGeometry
    private lateinit var discMesh: MeshGeometry

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNanos = 0L

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        varying vec3 vNormal;
        varying float vDepth;
        void main() {
            vec4 pos = uMVPMatrix * vec4(aPosition, 1.0);
            gl_Position = pos;
            vNormal = normalize(mat3(uModelMatrix) * aNormal);
            vDepth = pos.z;
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        uniform vec4 uColor;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbientColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uEmissive;
        varying vec3 vNormal;
        varying float vDepth;
        void main() {
            vec3 n = normalize(vNormal);
            float ndotl = max(dot(n, normalize(uSunDir)), 0.0);
            float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
            vec3 lit = uColor.rgb * (uAmbientColor * (0.65 + 0.35 * hemi) + uSunColor * ndotl * 0.88);
            vec3 baseColor = mix(lit, uColor.rgb, uEmissive);
            float fogFactor = clamp(exp(-uFogDensity * max(vDepth - 28.0, 0.0)), 0.0, 1.0);
            vec3 finalRgb = mix(uFogColor, baseColor, fogFactor);
            gl_FragColor = vec4(finalRgb, uColor.a);
        }
    """.trimIndent()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }

        uMvpHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        uModelHandle = GLES20.glGetUniformLocation(program, "uModelMatrix")
        uColorHandle = GLES20.glGetUniformLocation(program, "uColor")
        uSunDirHandle = GLES20.glGetUniformLocation(program, "uSunDir")
        uSunColorHandle = GLES20.glGetUniformLocation(program, "uSunColor")
        uAmbientHandle = GLES20.glGetUniformLocation(program, "uAmbientColor")
        uFogColorHandle = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogDensityHandle = GLES20.glGetUniformLocation(program, "uFogDensity")
        uEmissiveHandle = GLES20.glGetUniformLocation(program, "uEmissive")
        aPosHandle = GLES20.glGetAttribLocation(program, "aPosition")
        aNormalHandle = GLES20.glGetAttribLocation(program, "aNormal")

        cubeMesh = buildUnitCube()
        roofMesh = buildPyramidRoof()
        coneMesh = buildCone(8)
        cylinderMesh = buildCylinder(8)
        discMesh = buildDisc(12)

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / max(height, 1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, ratio, 0.4f, 340f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        worldState.stepSimulation(dt)

        // Compute Day/Night lighting atmosphere
        val hour = worldState.timeOfDayHours
        val lighting = computeAtmosphere(hour)

        GLES20.glClearColor(lighting.skyR, lighting.skyG, lighting.skyB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uSunDirHandle, lighting.sunX, lighting.sunY, lighting.sunZ)
        GLES20.glUniform3f(uSunColorHandle, lighting.sunR, lighting.sunG, lighting.sunB)
        GLES20.glUniform3f(uAmbientHandle, lighting.ambR, lighting.ambG, lighting.ambB)
        GLES20.glUniform3f(uFogColorHandle, lighting.skyR, lighting.skyG, lighting.skyB)
        GLES20.glUniform1f(uFogDensityHandle, if (worldState.fogEnabled) 0.0052f else 0.0005f)

        // Setup Third-Person Camera
        val camState = worldState.withLock {
            val inCar = activeVehicle() != null
            val dist = if (inCar) 14.5f else cameraDistance
            val focusY = if (inCar) 2.2f else playerY + 2.3f
            val horizDist = dist * cos(cameraPitchRad)
            val camX = playerX - sin(cameraYawRad) * horizDist
            val camZ = playerZ - cos(cameraYawRad) * horizDist
            val camY = (focusY + dist * sin(cameraPitchRad)).coerceAtLeast(1.8f)
            floatArrayOf(camX, camY, camZ, playerX, focusY, playerZ)
        }
        Matrix.setLookAtM(
            viewMatrix, 0,
            camState[0], camState[1], camState[2],
            camState[3], camState[4], camState[5],
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 1. Sun / Moon Celestial Body
        drawCelestialOrb(camState[3], camState[5], lighting)

        // 2. Ground terrain, village roads, highway, city avenues, park & pond
        for (p in worldState.groundPatches) {
            drawBox(p.x, p.y - 0.05f, p.z, p.width, 0.1f, p.depth, 0f, p.color)
        }

        // 3. Static Buildings (Village huts, Temple, Chai Stall, Dhaba, Highway Gantries, City Apartments, Shops, Park Fountain)
        val nightFactor = lighting.nightFactor
        for (b in worldState.staticBuildings) {
            drawStaticBuilding(b, nightFactor)
        }

        // 4. Dynamic Player Properties & Buildable Land Plots
        for (prop in worldState.dynamicProperties) {
            drawDynamicProperty(prop, nightFactor)
        }

        // 5. Trees (Banyan, Palm, Park Oak)
        for (t in worldState.trees) {
            drawTree(t)
        }

        // 6. Street Lamps (glow warm gold at dusk & night!)
        for (lamp in worldState.streetLamps) {
            drawStreetLamp(lamp, nightFactor)
        }

        // 7. Moving AI Highway Traffic
        if (worldState.trafficEnabled) {
            val trafficCopy = worldState.withLock { trafficVehicles.map { it.copy() } }
            for (car in trafficCopy) {
                drawTrafficVehicle(car, nightFactor)
            }
        }

        // 8. Drivable World & Garage Vehicles
        val vehiclesCopy = worldState.withLock { worldVehicles.map { it.copy() } }
        for (veh in vehiclesCopy) {
            drawPlayerVehicle(veh, nightFactor)
        }

        // 9. Third-Person Player Character (hidden inside closed car, visible on foot or riding motorcycle)
        val playerRender = worldState.withLock {
            val activeVeh = activeVehicle()
            val showChar = activeVeh == null || activeVeh.modelKey == VehicleModelKey.MOTORCYCLE
            Triple(
                showChar,
                floatArrayOf(playerX, playerY, playerZ, playerYawRad, walkAnimPhase, currentMoveSpeed, if (activeVeh != null) 1f else 0f),
                appearance
            )
        }
        if (playerRender.first) {
            val p = playerRender.second
            drawPlayerCharacter(
                x = p[0], y = p[1], z = p[2],
                yawRad = p[3], animPhase = p[4],
                speed = p[5], ridingMoto = p[6] > 0.5f,
                appearance = playerRender.third
            )
        }

        // 10. Glowing 3D Mission Waypoint Beacon
        val cp = worldState.getCurrentCheckpointCoords()
        if (cp != null) {
            drawMissionBeacon(cp.first, cp.second, worldState.beaconPulseTime)
        }
    }

    private fun drawCelestialOrb(centerX: Float, centerZ: Float, atm: AtmosphereState) {
        val dist = 165f
        val orbX = centerX + atm.sunX * dist
        val orbY = max(atm.sunY * dist, 12f)
        val orbZ = centerZ + atm.sunZ * dist
        val orbColor = if (atm.nightFactor > 0.5f) {
            RgbaColor(0.88f, 0.93f, 1.0f, 1f)
        } else {
            RgbaColor(1.0f, 0.92f, 0.62f, 1f)
        }
        drawMesh(cubeMesh, orbX, orbY, orbZ, 8.5f, 8.5f, 8.5f, 0f, orbColor, emissive = 1f)
    }

    private fun drawStaticBuilding(b: StaticBuilding, nightFactor: Float) {
        when (b.style) {
            BuildingStyle.VILLAGE_HUT -> {
                // Ground shadow
                if (worldState.shadowsEnabled) {
                    drawShadow(b.x, b.z, b.width * 0.62f, b.depth * 0.62f)
                }
                // Plinth
                drawBox(b.x, 0.35f, b.z, b.width + 1.2f, 0.7f, b.depth + 1.2f, 0f, RgbaColor(0.68f, 0.42f, 0.28f))
                // Main walls
                drawBox(b.x, 0.7f + b.height * 0.45f, b.z, b.width, b.height * 0.9f, b.depth, 0f, b.wallColor)
                // Sloped terracotta roof
                drawMesh(roofMesh, b.x, 0.7f + b.height * 0.9f, b.z, b.width * 1.15f, b.height * 0.55f, b.depth * 1.15f, 0f, b.roofColor)
                // Door & warm glowing windows at night
                drawBox(b.x, 1.9f, b.z + b.depth * 0.51f, 1.8f, 2.5f, 0.25f, 0f, b.accentColor)
                val winColor = if (nightFactor > 0.35f) RgbaColor(1f, 0.85f, 0.42f) else RgbaColor(0.26f, 0.36f, 0.44f)
                val winEmissive = if (nightFactor > 0.35f) 0.85f else 0f
                drawBox(b.x - b.width * 0.28f, 2.8f, b.z + b.depth * 0.51f, 1.5f, 1.3f, 0.25f, 0f, winColor, winEmissive)
                drawBox(b.x + b.width * 0.28f, 2.8f, b.z + b.depth * 0.51f, 1.5f, 1.3f, 0.25f, 0f, winColor, winEmissive)
            }

            BuildingStyle.VILLAGE_TEMPLE -> {
                if (worldState.shadowsEnabled) drawShadow(b.x, b.z, b.width * 0.68f, b.depth * 0.68f)
                drawBox(b.x, 0.6f, b.z, b.width + 2.4f, 1.2f, b.depth + 2.4f, 0f, RgbaColor(0.84f, 0.78f, 0.68f))
                drawBox(b.x, 3.8f, b.z, b.width * 0.85f, 5.2f, b.depth * 0.85f, 0f, b.wallColor)
                // Stepped saffron shikhara spire
                drawMesh(roofMesh, b.x, 6.4f, b.z, b.width * 0.86f, 3.2f, b.depth * 0.86f, 0f, b.roofColor)
                drawMesh(roofMesh, b.x, 9.2f, b.z, b.width * 0.52f, 3.4f, b.depth * 0.52f, 0f, b.roofColor)
                drawBox(b.x, 12.8f, b.z, 1.0f, 1.2f, 1.0f, 0f, b.accentColor, emissive = 0.3f)
            }

            BuildingStyle.CHAI_STALL, BuildingStyle.DHABA -> {
                if (worldState.shadowsEnabled) drawShadow(b.x, b.z, b.width * 0.6f, b.depth * 0.6f)
                drawBox(b.x, b.height * 0.5f, b.z, b.width, b.height, b.depth, 0f, b.wallColor)
                // Bright striped awning
                drawBox(b.x, b.height + 0.25f, b.z + 0.6f, b.width + 1.4f, 0.5f, b.depth + 1.8f, 0f, b.roofColor)
                drawBox(b.x, 1.3f, b.z + b.depth * 0.52f, b.width * 0.75f, 1.1f, 0.5f, 0f, b.accentColor)
            }

            BuildingStyle.HIGHWAY_GANTRY -> {
                // Twin side pillars + overhead green highway sign board
                drawBox(b.x - b.width * 0.48f, b.height * 0.5f, b.z, 1.1f, b.height, 1.1f, 0f, b.wallColor)
                drawBox(b.x + b.width * 0.48f, b.height * 0.5f, b.z, 1.1f, b.height, 1.1f, 0f, b.wallColor)
                drawBox(b.x, b.height - 0.5f, b.z, b.width, 1.0f, 1.2f, 0f, b.wallColor)
                drawBox(b.x, b.height - 0.5f, b.z, b.width * 0.65f, 2.4f, 1.45f, 0f, b.roofColor, emissive = nightFactor * 0.4f)
            }

            BuildingStyle.CITY_APARTMENT -> {
                if (worldState.shadowsEnabled) drawShadow(b.x, b.z, b.width * 0.62f, b.depth * 0.62f)
                drawBox(b.x, b.height * 0.5f, b.z, b.width, b.height, b.depth, 0f, b.wallColor)
                // Roof parapet + classic Indian rooftop water tank
                drawBox(b.x, b.height + 0.5f, b.z, b.width + 0.6f, 1.0f, b.depth + 0.6f, 0f, b.roofColor)
                drawMesh(cylinderMesh, b.x - b.width * 0.25f, b.height + 2.0f, b.z, 1.5f, 2.2f, 1.5f, 0f, RgbaColor(0.18f, 0.22f, 0.26f))
                // Floor window bands
                val floors = (b.height / 4.2f).toInt().coerceIn(2, 6)
                val winColor = if (nightFactor > 0.35f) RgbaColor(1f, 0.88f, 0.52f) else b.accentColor
                val winEm = if (nightFactor > 0.35f) 0.78f else 0.05f
                for (f in 1..floors) {
                    val wy = f * 3.6f
                    if (wy < b.height - 1.5f) {
                        drawBox(b.x, wy, b.z + b.depth * 0.51f, b.width * 0.72f, 1.15f, 0.2f, 0f, winColor, winEm)
                        drawBox(b.x, wy, b.z - b.depth * 0.51f, b.width * 0.72f, 1.15f, 0.2f, 0f, winColor, winEm)
                    }
                }
            }

            BuildingStyle.CITY_SHOP -> {
                if (worldState.shadowsEnabled) drawShadow(b.x, b.z, b.width * 0.6f, b.depth * 0.6f)
                drawBox(b.x, b.height * 0.5f, b.z, b.width, b.height, b.depth, 0f, b.wallColor)
                drawBox(b.x, b.height + 0.4f, b.z, b.width + 0.8f, 0.9f, b.depth + 0.8f, 0f, b.roofColor)
                // Bright shopfront signboard & awning
                drawBox(b.x, 3.6f, b.z + b.depth * 0.55f, b.width * 0.92f, 0.9f, 1.4f, 0f, b.accentColor, emissive = nightFactor * 0.65f)
                val glassColor = if (nightFactor > 0.3f) RgbaColor(1f, 0.92f, 0.64f) else RgbaColor(0.24f, 0.52f, 0.64f)
                drawBox(b.x, 1.7f, b.z + b.depth * 0.51f, b.width * 0.76f, 2.4f, 0.25f, 0f, glassColor, emissive = nightFactor * 0.7f)
            }

            BuildingStyle.PARK_FOUNTAIN -> {
                drawMesh(cylinderMesh, b.x, 0.5f, b.z, b.width * 0.5f, 1.0f, b.depth * 0.5f, 0f, b.wallColor)
                drawMesh(cylinderMesh, b.x, 0.95f, b.z, b.width * 0.43f, 0.35f, b.depth * 0.43f, 0f, b.roofColor, emissive = 0.15f)
                drawMesh(cylinderMesh, b.x, 2.0f, b.z, 0.9f, 2.4f, 0.9f, 0f, b.wallColor)
                drawMesh(coneMesh, b.x, 3.5f, b.z, 1.6f, 1.3f, 1.6f, 0f, RgbaColor(0.45f, 0.86f, 0.98f), emissive = 0.25f)
            }
        }
    }

    private fun drawDynamicProperty(prop: DynamicPropertyVisual, nightFactor: Float) {
        val x = prop.x
        val z = prop.z
        // Property plot base slab / grass pad
        val padColor = if (prop.owned) RgbaColor(0.32f, 0.68f, 0.38f) else RgbaColor(0.62f, 0.58f, 0.44f)
        drawBox(x, 0.08f, z, 22f, 0.16f, 20f, 0f, padColor)

        // Corner boundary posts
        val postColor = if (prop.owned) RgbaColor(0.98f, 0.76f, 0.24f) else RgbaColor(0.90f, 0.34f, 0.24f)
        for (dx in floatArrayOf(-10.5f, 10.5f)) {
            for (dz in floatArrayOf(-9.5f, 9.5f)) {
                drawBox(x + dx, 0.8f, z + dz, 0.45f, 1.6f, 0.45f, 0f, postColor)
            }
        }

        // Front Signpost
        drawBox(x - 8.5f, 1.2f, z - 8.8f, 0.25f, 2.4f, 0.25f, 0f, RgbaColor(0.42f, 0.28f, 0.16f))
        drawBox(x - 8.5f, 2.2f, z - 8.8f, 2.6f, 1.2f, 0.22f, 0f, postColor, emissive = if (prop.owned) 0.25f else 0.15f)

        val winColor = if (nightFactor > 0.35f) RgbaColor(1f, 0.88f, 0.48f) else RgbaColor(0.24f, 0.48f, 0.62f)
        val winEm = if (nightFactor > 0.35f) 0.85f else 0.05f

        when (prop.builtTier) {
            BuiltHouseTier.EMPTY -> {
                // Foundation marker pegs in the middle of empty land plot
                drawBox(x, 0.22f, z, 10f, 0.25f, 8f, 0f, RgbaColor(0.75f, 0.72f, 0.64f))
            }

            BuiltHouseTier.STARTER_HOUSE -> {
                drawBox(x, 2.6f, z, 10f, 5.0f, 8.5f, 0f, prop.wallColor)
                drawMesh(roofMesh, x, 5.1f, z, 11.4f, 3.0f, 9.8f, 0f, prop.roofColor)
                drawBox(x, 1.6f, z - 4.35f, 1.8f, 2.6f, 0.25f, 0f, RgbaColor(0.45f, 0.26f, 0.14f))
                drawBox(x - 2.8f, 2.8f, z - 4.35f, 1.6f, 1.4f, 0.25f, 0f, winColor, winEm)
                drawBox(x + 2.8f, 2.8f, z - 4.35f, 1.6f, 1.4f, 0.25f, 0f, winColor, winEm)
            }

            BuiltHouseTier.MODERN_HOUSE -> {
                drawBox(x, 2.8f, z, 12.5f, 5.4f, 10f, 0f, prop.wallColor)
                drawBox(x + 1.5f, 7.2f, z + 0.5f, 9.2f, 4.0f, 8.4f, 0f, prop.wallColor)
                drawBox(x, 5.6f, z - 0.5f, 13.4f, 0.6f, 11.2f, 0f, prop.roofColor)
                drawBox(x + 1.5f, 9.4f, z + 0.5f, 10.0f, 0.6f, 9.2f, 0f, prop.roofColor)
                drawBox(x - 1.5f, 2.8f, z - 5.1f, 5.2f, 2.8f, 0.25f, 0f, winColor, winEm)
                drawBox(x + 1.5f, 7.2f, z - 3.8f, 5.4f, 2.2f, 0.25f, 0f, winColor, winEm)
            }

            BuiltHouseTier.LUXURY_HOUSE -> {
                drawBox(x, 3.0f, z, 15.5f, 5.8f, 11.5f, 0f, prop.wallColor)
                drawBox(x, 7.8f, z + 0.6f, 12.0f, 4.4f, 9.6f, 0f, prop.wallColor)
                drawMesh(roofMesh, x, 10.0f, z + 0.6f, 13.4f, 3.2f, 10.8f, 0f, prop.roofColor)
                drawBox(x, 2.6f, z - 5.85f, 8.0f, 3.2f, 0.25f, 0f, winColor, winEm)
                drawBox(x, 7.6f, z - 4.3f, 7.2f, 2.4f, 0.25f, 0f, winColor, winEm)
            }

            BuiltHouseTier.PREMIUM_MANSION -> {
                // Grand central mansion + twin side wings + golden dome
                drawBox(x, 3.6f, z, 17.5f, 7.0f, 12.5f, 0f, prop.wallColor)
                drawBox(x, 9.2f, z, 13.0f, 4.8f, 10.0f, 0f, prop.wallColor)
                drawMesh(roofMesh, x, 11.6f, z, 14.2f, 3.8f, 11.2f, 0f, prop.roofColor)
                drawMesh(coneMesh, x, 15.0f, z, 2.8f, 2.6f, 2.8f, 0f, RgbaColor(0.96f, 0.78f, 0.22f), emissive = 0.2f)
                drawBox(x, 3.2f, z - 6.35f, 11.5f, 3.8f, 0.25f, 0f, winColor, winEm)
                drawBox(x, 9.0f, z - 5.1f, 8.6f, 2.6f, 0.25f, 0f, winColor, winEm)
            }
        }

        // Optional Garden Trees & Flower Beds
        if (prop.gardenEnabled) {
            drawMesh(coneMesh, x - 8.2f, 2.6f, z + 6.5f, 1.6f, 3.4f, 1.6f, 0f, RgbaColor(0.18f, 0.68f, 0.30f))
            drawMesh(coneMesh, x + 8.2f, 2.6f, z + 6.5f, 1.6f, 3.4f, 1.6f, 0f, RgbaColor(0.22f, 0.72f, 0.34f))
            drawBox(x - 6.2f, 0.45f, z - 7.5f, 3.2f, 0.55f, 1.4f, 0f, RgbaColor(0.95f, 0.38f, 0.52f))
            drawBox(x + 6.2f, 0.45f, z - 7.5f, 3.2f, 0.55f, 1.4f, 0f, RgbaColor(0.98f, 0.78f, 0.24f))
        }

        // Optional Private Garage Annex
        if (prop.garageEnabled) {
            drawBox(x + 8.6f, 2.1f, z - 2.2f, 5.2f, 4.0f, 6.8f, 0f, prop.wallColor)
            drawBox(x + 8.6f, 4.25f, z - 2.2f, 5.8f, 0.45f, 7.2f, 0f, prop.roofColor)
            drawBox(x + 8.6f, 1.6f, z - 5.65f, 3.8f, 2.8f, 0.2f, 0f, RgbaColor(0.32f, 0.36f, 0.40f))
        }
    }

    private fun drawTree(t: WorldTree) {
        if (worldState.shadowsEnabled) {
            drawShadow(t.x, t.z, 2.6f * t.scale, 2.6f * t.scale)
        }
        val trunkColor = RgbaColor(0.46f, 0.30f, 0.17f)
        when (t.type) {
            TreeType.PALM -> {
                drawMesh(cylinderMesh, t.x, 3.4f * t.scale, t.z, 0.42f * t.scale, 6.8f * t.scale, 0.42f * t.scale, 0f, trunkColor)
                val leaf = RgbaColor(0.20f, 0.68f, 0.26f)
                val topY = 6.7f * t.scale
                drawBox(t.x + 1.5f * t.scale, topY, t.z, 3.2f * t.scale, 0.32f * t.scale, 1.0f * t.scale, 0f, leaf)
                drawBox(t.x - 1.5f * t.scale, topY, t.z, 3.2f * t.scale, 0.32f * t.scale, 1.0f * t.scale, 0f, leaf)
                drawBox(t.x, topY, t.z + 1.5f * t.scale, 1.0f * t.scale, 0.32f * t.scale, 3.2f * t.scale, 0f, leaf)
                drawBox(t.x, topY, t.z - 1.5f * t.scale, 1.0f * t.scale, 0.32f * t.scale, 3.2f * t.scale, 0f, leaf)
            }

            TreeType.BANYAN -> {
                drawMesh(cylinderMesh, t.x, 2.2f * t.scale, t.z, 1.15f * t.scale, 4.4f * t.scale, 1.15f * t.scale, 0f, trunkColor)
                // Aerial hanging roots
                drawMesh(cylinderMesh, t.x + 1.6f * t.scale, 2.0f * t.scale, t.z + 0.8f * t.scale, 0.16f * t.scale, 4.0f * t.scale, 0.16f * t.scale, 0f, trunkColor)
                drawMesh(cylinderMesh, t.x - 1.5f * t.scale, 2.0f * t.scale, t.z - 0.9f * t.scale, 0.16f * t.scale, 4.0f * t.scale, 0.16f * t.scale, 0f, trunkColor)
                val canopy = RgbaColor(0.18f, 0.56f, 0.22f)
                val canopyLight = RgbaColor(0.26f, 0.66f, 0.28f)
                drawBox(t.x, 4.9f * t.scale, t.z, 5.2f * t.scale, 2.6f * t.scale, 5.2f * t.scale, 0f, canopy)
                drawBox(t.x + 1.4f * t.scale, 5.6f * t.scale, t.z - 0.8f * t.scale, 3.2f * t.scale, 2.2f * t.scale, 3.2f * t.scale, 0f, canopyLight)
                drawBox(t.x - 1.3f * t.scale, 5.4f * t.scale, t.z + 1.1f * t.scale, 3.0f * t.scale, 2.0f * t.scale, 3.0f * t.scale, 0f, canopyLight)
            }

            TreeType.PARK_OAK -> {
                drawMesh(cylinderMesh, t.x, 1.8f * t.scale, t.z, 0.48f * t.scale, 3.6f * t.scale, 0.48f * t.scale, 0f, trunkColor)
                drawMesh(coneMesh, t.x, 4.4f * t.scale, t.z, 2.4f * t.scale, 3.6f * t.scale, 2.4f * t.scale, 0f, RgbaColor(0.22f, 0.64f, 0.28f))
                drawMesh(coneMesh, t.x, 6.2f * t.scale, t.z, 1.7f * t.scale, 2.6f * t.scale, 1.7f * t.scale, 0f, RgbaColor(0.28f, 0.72f, 0.34f))
            }
        }
    }

    private fun drawStreetLamp(lamp: StreetLamp, nightFactor: Float) {
        drawMesh(cylinderMesh, lamp.x, 3.6f, lamp.z, 0.14f, 7.2f, 0.14f, 0f, RgbaColor(0.26f, 0.30f, 0.34f))
        val bulbColor = if (nightFactor > 0.25f) RgbaColor(1.0f, 0.90f, 0.55f) else RgbaColor(0.75f, 0.80f, 0.82f)
        val em = if (nightFactor > 0.25f) 1.0f else 0.1f
        if (abs(lamp.armDirX) > 0.1f) {
            drawBox(lamp.x, 7.1f, lamp.z, 2.6f, 0.18f, 0.18f, 0f, RgbaColor(0.30f, 0.34f, 0.38f))
            drawBox(lamp.x - 1.25f, 6.95f, lamp.z, 0.55f, 0.32f, 0.45f, 0f, bulbColor, em)
            drawBox(lamp.x + 1.25f, 6.95f, lamp.z, 0.55f, 0.32f, 0.45f, 0f, bulbColor, em)
        } else {
            drawBox(lamp.x, 7.2f, lamp.z, 0.7f, 0.45f, 0.7f, 0f, bulbColor, em)
        }
    }

    private fun drawTrafficVehicle(car: TrafficVehicle, nightFactor: Float) {
        val yaw = if (car.laneDirZ > 0f) 0f else PI.toFloat()
        if (worldState.shadowsEnabled) drawShadow(car.x, car.z, 1.7f, if (car.isTruck) 3.4f else 2.5f)
        if (car.isTruck) {
            drawBox(car.x, 1.6f, car.z - car.laneDirZ * 0.7f, 2.5f, 2.4f, 4.6f, yaw, car.bodyColor)
            drawBox(car.x, 1.3f, car.z + car.laneDirZ * 2.2f, 2.3f, 1.9f, 1.8f, yaw, RgbaColor(0.95f, 0.82f, 0.28f))
        } else {
            drawBox(car.x, 0.85f, car.z, 2.1f, 1.0f, 4.2f, yaw, car.bodyColor)
            drawBox(car.x, 1.6f, car.z - car.laneDirZ * 0.2f, 1.85f, 0.85f, 2.2f, yaw, RgbaColor(0.84f, 0.92f, 0.96f))
        }
        if (nightFactor > 0.3f) {
            val frontZ = car.z + car.laneDirZ * (if (car.isTruck) 3.15f else 2.15f)
            drawBox(car.x - 0.65f, 0.85f, frontZ, 0.35f, 0.26f, 0.15f, yaw, RgbaColor(1f, 0.96f, 0.70f), emissive = 1f)
            drawBox(car.x + 0.65f, 0.85f, frontZ, 0.35f, 0.26f, 0.15f, yaw, RgbaColor(1f, 0.96f, 0.70f), emissive = 1f)
        }
    }

    private fun drawPlayerVehicle(v: WorldVehicleState, nightFactor: Float) {
        val sinY = sin(v.yawRad)
        val cosY = cos(v.yawRad)
        val wheelColor = RgbaColor(0.14f, 0.15f, 0.17f)
        val glassColor = RgbaColor(0.24f, 0.42f, 0.56f)

        if (worldState.shadowsEnabled) {
            val sw = if (v.modelKey == VehicleModelKey.MOTORCYCLE) 0.9f else 1.75f
            val sd = if (v.modelKey == VehicleModelKey.MOTORCYCLE) 1.6f else 2.65f
            drawShadow(v.x, v.z, sw, sd)
        }

        fun drawLocalPart(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: RgbaColor, em: Float = 0f) {
            val wx = v.x + lx * cosY + lz * sinY
            val wz = v.z - lx * sinY + lz * cosY
            drawBox(wx, ly, wz, sx, sy, sz, v.yawRad, col, em)
        }

        when (v.modelKey) {
            VehicleModelKey.MOTORCYCLE -> {
                drawLocalPart(0f, 0.72f, 0f, 0.52f, 0.65f, 2.0f, v.paintColor)
                drawLocalPart(0f, 1.05f, 0.35f, 0.48f, 0.32f, 0.75f, v.accentColor)
                drawLocalPart(0f, 1.22f, 0.75f, 0.95f, 0.12f, 0.14f, RgbaColor(0.75f, 0.78f, 0.82f))
                drawLocalPart(0f, 0.42f, 0.85f, 0.28f, 0.75f, 0.75f, wheelColor)
                drawLocalPart(0f, 0.42f, -0.82f, 0.32f, 0.75f, 0.75f, wheelColor)
                drawLocalPart(0f, 0.98f, 1.05f, 0.28f, 0.28f, 0.18f, RgbaColor(1f, 0.94f, 0.64f), if (nightFactor > 0.25f) 1f else 0.3f)
            }

            VehicleModelKey.AUTO_RICKSHAW -> {
                drawLocalPart(0f, 0.85f, 0f, 1.65f, 0.85f, 2.75f, v.paintColor)
                drawLocalPart(0f, 1.75f, -0.15f, 1.58f, 1.1f, 2.15f, v.accentColor)
                drawLocalPart(0f, 1.55f, 0.92f, 1.38f, 0.72f, 0.14f, glassColor)
                drawLocalPart(0f, 0.38f, 1.15f, 0.35f, 0.68f, 0.68f, wheelColor)
                drawLocalPart(-0.78f, 0.38f, -0.85f, 0.35f, 0.68f, 0.68f, wheelColor)
                drawLocalPart(0.78f, 0.38f, -0.85f, 0.35f, 0.68f, 0.68f, wheelColor)
                drawLocalPart(0f, 0.9f, 1.4f, 0.42f, 0.30f, 0.14f, RgbaColor(1f, 0.95f, 0.65f), if (nightFactor > 0.25f) 1f else 0.3f)
            }

            VehicleModelKey.SUV -> {
                drawLocalPart(0f, 0.98f, 0f, 2.25f, 1.05f, 4.55f, v.paintColor)
                drawLocalPart(0f, 1.85f, -0.25f, 2.05f, 0.95f, 2.85f, v.paintColor)
                drawLocalPart(0f, 1.82f, -0.25f, 2.10f, 0.65f, 2.55f, glassColor)
                drawLocalPart(0f, 2.38f, -0.25f, 1.75f, 0.14f, 2.2f, v.accentColor)
                for (wx in floatArrayOf(-1.08f, 1.08f)) {
                    for (wz in floatArrayOf(1.38f, -1.38f)) {
                        drawLocalPart(wx, 0.48f, wz, 0.42f, 0.92f, 0.92f, wheelColor)
                    }
                }
                val headEm = if (nightFactor > 0.25f) 1f else 0.25f
                drawLocalPart(-0.72f, 1.05f, 2.30f, 0.44f, 0.28f, 0.14f, RgbaColor(1f, 0.95f, 0.68f), headEm)
                drawLocalPart(0.72f, 1.05f, 2.30f, 0.44f, 0.28f, 0.14f, RgbaColor(1f, 0.95f, 0.68f), headEm)
            }

            VehicleModelKey.SPORT_SEDAN -> {
                drawLocalPart(0f, 0.72f, 0f, 2.15f, 0.78f, 4.65f, v.paintColor)
                drawLocalPart(0f, 1.32f, -0.20f, 1.82f, 0.62f, 2.15f, glassColor)
                drawLocalPart(0f, 1.15f, -2.15f, 2.05f, 0.16f, 0.45f, v.accentColor) // rear spoiler
                drawLocalPart(0f, 1.13f, 0.35f, 0.55f, 0.06f, 4.55f, v.accentColor) // racing stripe
                for (wx in floatArrayOf(-1.02f, 1.02f)) {
                    for (wz in floatArrayOf(1.42f, -1.42f)) {
                        drawLocalPart(wx, 0.40f, wz, 0.38f, 0.78f, 0.78f, wheelColor)
                    }
                }
                val headEm = if (nightFactor > 0.25f) 1f else 0.3f
                drawLocalPart(-0.70f, 0.78f, 2.35f, 0.45f, 0.22f, 0.14f, RgbaColor(0.95f, 0.98f, 1f), headEm)
                drawLocalPart(0.70f, 0.78f, 2.35f, 0.45f, 0.22f, 0.14f, RgbaColor(0.95f, 0.98f, 1f), headEm)
            }

            VehicleModelKey.HATCHBACK -> {
                drawLocalPart(0f, 0.78f, 0f, 2.02f, 0.85f, 3.85f, v.paintColor)
                drawLocalPart(0f, 1.48f, -0.25f, 1.82f, 0.75f, 2.15f, v.paintColor)
                drawLocalPart(0f, 1.46f, -0.25f, 1.86f, 0.54f, 1.88f, glassColor)
                drawLocalPart(0f, 0.45f, 1.94f, 1.80f, 0.22f, 0.14f, v.accentColor)
                for (wx in floatArrayOf(-0.98f, 0.98f)) {
                    for (wz in floatArrayOf(1.18f, -1.18f)) {
                        drawLocalPart(wx, 0.38f, wz, 0.36f, 0.74f, 0.74f, wheelColor)
                    }
                }
                val headEm = if (nightFactor > 0.25f) 1f else 0.25f
                drawLocalPart(-0.65f, 0.85f, 1.95f, 0.38f, 0.24f, 0.14f, RgbaColor(1f, 0.96f, 0.72f), headEm)
                drawLocalPart(0.65f, 0.85f, 1.95f, 0.38f, 0.24f, 0.14f, RgbaColor(1f, 0.96f, 0.72f), headEm)
            }
        }
    }

    private fun drawPlayerCharacter(
        x: Float,
        y: Float,
        z: Float,
        yawRad: Float,
        animPhase: Float,
        speed: Float,
        ridingMoto: Boolean,
        appearance: PlayerVisualAppearance
    ) {
        if (worldState.shadowsEnabled && !ridingMoto) {
            drawShadow(x, z, 0.75f, 0.75f)
        }
        val baseY = if (ridingMoto) y + 0.55f else y
        val sinY = sin(yawRad)
        val cosY = cos(yawRad)
        val swing = if (ridingMoto) 0f else sin(animPhase) * (speed / 10f).coerceIn(0f, 1f) * 0.48f
        val bob = if (ridingMoto) 0f else abs(sin(animPhase)) * (speed / 10f).coerceIn(0f, 1f) * 0.11f

        fun drawLimb(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, sz: Float, col: RgbaColor) {
            val wx = x + lx * cosY + lz * sinY
            val wz = z - lx * sinY + lz * cosY
            drawBox(wx, baseY + ly + bob, wz, sx, sy, sz, yawRad, col)
        }

        val shoeColor = RgbaColor(0.18f, 0.19f, 0.22f)
        // Left & right legs
        drawLimb(-0.22f, 0.55f, swing * 0.65f, 0.30f, 0.96f, 0.32f, appearance.pantsColor)
        drawLimb(0.22f, 0.55f, -swing * 0.65f, 0.30f, 0.96f, 0.32f, appearance.pantsColor)
        drawLimb(-0.22f, 0.12f, swing * 0.65f + 0.06f, 0.32f, 0.22f, 0.44f, shoeColor)
        drawLimb(0.22f, 0.12f, -swing * 0.65f + 0.06f, 0.32f, 0.22f, 0.44f, shoeColor)

        // Torso
        drawLimb(0f, 1.48f, 0f, 0.84f, 0.98f, 0.46f, appearance.shirtColor)

        // Arms
        drawLimb(-0.56f, 1.45f, if (ridingMoto) 0.32f else -swing * 0.58f, 0.25f, 0.86f, 0.26f, appearance.shirtColor)
        drawLimb(0.56f, 1.45f, if (ridingMoto) 0.32f else swing * 0.58f, 0.25f, 0.86f, 0.26f, appearance.shirtColor)

        // Head
        drawLimb(0f, 2.28f, 0f, 0.58f, 0.58f, 0.58f, appearance.skinTone)
        // Hair / Headwear
        when (appearance.hatStyle) {
            HatStyle.NONE -> {
                drawLimb(0f, 2.58f, -0.02f, 0.62f, 0.18f, 0.62f, RgbaColor(0.14f, 0.11f, 0.10f))
            }
            HatStyle.CAP -> {
                drawLimb(0f, 2.60f, 0f, 0.64f, 0.22f, 0.64f, RgbaColor(0.14f, 0.48f, 0.88f))
                drawLimb(0f, 2.52f, 0.36f, 0.60f, 0.09f, 0.34f, RgbaColor(0.10f, 0.36f, 0.72f))
            }
            HatStyle.TURBAN -> {
                drawLimb(0f, 2.66f, 0f, 0.76f, 0.38f, 0.76f, RgbaColor(0.98f, 0.52f, 0.14f))
                drawLimb(0f, 2.86f, 0.14f, 0.32f, 0.18f, 0.24f, RgbaColor(0.98f, 0.82f, 0.22f))
            }
            HatStyle.HELMET -> {
                drawLimb(0f, 2.38f, 0f, 0.70f, 0.68f, 0.70f, RgbaColor(0.92f, 0.24f, 0.24f))
                drawLimb(0f, 2.34f, 0.32f, 0.58f, 0.24f, 0.12f, RgbaColor(0.15f, 0.20f, 0.26f))
            }
        }
    }

    private fun drawMissionBeacon(x: Float, z: Float, pulseTime: Float) {
        val bob = sin(pulseTime * 3.5f) * 1.1f
        val spin = pulseTime * 1.8f
        // Tall translucent glowing beacon pillar
        drawMesh(
            cylinderMesh, x, 14f, z, 1.35f, 28f, 1.35f, 0f,
            RgbaColor(1.0f, 0.80f, 0.22f, 0.34f), emissive = 1.0f
        )
        // Ground target ring
        drawMesh(
            discMesh, x, 0.16f, z, 4.2f, 1f, 4.2f, 0f,
            RgbaColor(0.18f, 0.90f, 0.82f, 0.55f), emissive = 1.0f
        )
        // Floating spinning diamond marker
        drawBox(x, 5.8f + bob, z, 1.8f, 1.8f, 1.8f, spin, RgbaColor(1.0f, 0.85f, 0.20f, 0.95f), emissive = 1.0f)
    }

    private fun drawShadow(x: Float, z: Float, radiusX: Float, radiusZ: Float) {
        drawMesh(discMesh, x, 0.11f, z, radiusX, 1f, radiusZ, 0f, RgbaColor(0.05f, 0.08f, 0.10f, 0.30f), emissive = 1f)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yawRad: Float,
        color: RgbaColor,
        emissive: Float = 0f
    ) {
        drawMesh(cubeMesh, x, y, z, sx, sy, sz, yawRad, color, emissive)
    }

    private fun drawMesh(
        mesh: MeshGeometry,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yawRad: Float,
        color: RgbaColor,
        emissive: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (abs(yawRad) > 0.0001f) {
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)
        }
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(uColorHandle, color.r, color.g, color.b, color.a)
        GLES20.glUniform1f(uEmissiveHandle, emissive)

        val stride = 6 * 4
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(aPosHandle)
        GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)

        mesh.buffer.position(3)
        GLES20.glEnableVertexAttribArray(aNormalHandle)
        GLES20.glVertexAttribPointer(aNormalHandle, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private data class AtmosphereState(
        val skyR: Float, val skyG: Float, val skyB: Float,
        val sunX: Float, val sunY: Float, val sunZ: Float,
        val sunR: Float, val sunG: Float, val sunB: Float,
        val ambR: Float, val ambG: Float, val ambB: Float,
        val nightFactor: Float
    )

    private fun computeAtmosphere(hour: Float): AtmosphereState {
        // Sun arc across sky from 6:00 (sunrise) to 18:00 (sunset)
        val sunAngle = ((hour - 6f) / 12f) * PI.toFloat()
        val sunElevation = sin(sunAngle)
        val sunDirX = cos(sunAngle)
        val sunDirY = if (sunElevation > 0f) sunElevation else -sunElevation * 0.65f + 0.25f
        val sunDirZ = 0.35f

        val nightFactor = when {
            hour in 7.5f..16.5f -> 0f
            hour in 19.5f..24f || hour in 0f..4.8f -> 1f
            hour in 4.8f..7.5f -> 1f - (hour - 4.8f) / 2.7f
            else -> (hour - 16.5f) / 3.0f
        }.coerceIn(0f, 1f)

        val sunsetFactor = when {
            hour in 16.2f..19.2f -> 1f - abs(hour - 17.7f) / 1.5f
            hour in 5.2f..7.6f -> 1f - abs(hour - 6.4f) / 1.2f
            else -> 0f
        }.coerceIn(0f, 1f)

        // Blend Day sky -> Golden Sunset -> Deep Indigo Night
        var skyR = lerp(0.36f, 0.06f, nightFactor)
        var skyG = lerp(0.74f, 0.10f, nightFactor)
        var skyB = lerp(0.92f, 0.22f, nightFactor)
        skyR = lerp(skyR, 0.96f, sunsetFactor * 0.72f)
        skyG = lerp(skyG, 0.52f, sunsetFactor * 0.68f)
        skyB = lerp(skyB, 0.34f, sunsetFactor * 0.62f)

        var sunR = lerp(1.0f, 0.34f, nightFactor)
        var sunG = lerp(0.96f, 0.44f, nightFactor)
        var sunB = lerp(0.86f, 0.72f, nightFactor)
        sunR = lerp(sunR, 1.0f, sunsetFactor * 0.8f)
        sunG = lerp(sunG, 0.64f, sunsetFactor * 0.7f)
        sunB = lerp(sunB, 0.38f, sunsetFactor * 0.7f)

        val ambR = lerp(0.56f, 0.18f, nightFactor)
        val ambG = lerp(0.60f, 0.22f, nightFactor)
        val ambB = lerp(0.66f, 0.34f, nightFactor)

        return AtmosphereState(
            skyR, skyG, skyB,
            sunDirX, sunDirY, sunDirZ,
            sunR, sunG, sunB,
            ambR, ambG, ambB,
            nightFactor
        )
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun buildUnitCube(): MeshGeometry {
        val v = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 0.5f, 0.5f, 0.5f, 0f, 0f, 1f,
            -0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 0.5f, 0.5f, 0.5f, 0f, 0f, 1f, -0.5f, 0.5f, 0.5f, 0f, 0f, 1f,
            // Back (-Z)
            0.5f, -0.5f, -0.5f, 0f, 0f, -1f, -0.5f, -0.5f, -0.5f, 0f, 0f, -1f, -0.5f, 0.5f, -0.5f, 0f, 0f, -1f,
            0.5f, -0.5f, -0.5f, 0f, 0f, -1f, -0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 0.5f, 0.5f, -0.5f, 0f, 0f, -1f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, -0.5f, -0.5f, 0.5f, -1f, 0f, 0f, -0.5f, 0.5f, 0.5f, -1f, 0f, 0f,
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, -0.5f, 0.5f, 0.5f, -1f, 0f, 0f, -0.5f, 0.5f, -0.5f, -1f, 0f, 0f,
            // Right (+X)
            0.5f, -0.5f, 0.5f, 1f, 0f, 0f, 0.5f, -0.5f, -0.5f, 1f, 0f, 0f, 0.5f, 0.5f, -0.5f, 1f, 0f, 0f,
            0.5f, -0.5f, 0.5f, 1f, 0f, 0f, 0.5f, 0.5f, -0.5f, 1f, 0f, 0f, 0.5f, 0.5f, 0.5f, 1f, 0f, 0f,
            // Top (+Y)
            -0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 0.5f, 0.5f, -0.5f, 0f, 1f, 0f,
            -0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 0.5f, 0.5f, -0.5f, 0f, 1f, 0f, -0.5f, 0.5f, -0.5f, 0f, 1f, 0f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0.5f, -0.5f, 0.5f, 0f, -1f, 0f,
            -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0.5f, -0.5f, 0.5f, 0f, -1f, 0f, -0.5f, -0.5f, 0.5f, 0f, -1f, 0f
        )
        return MeshGeometry(v)
    }

    private fun buildPyramidRoof(): MeshGeometry {
        // Base at y=0, apex at y=1
        val v = floatArrayOf(
            // Front
            -0.5f, 0f, 0.5f, 0f, 0.6f, 0.8f, 0.5f, 0f, 0.5f, 0f, 0.6f, 0.8f, 0f, 1f, 0f, 0f, 0.6f, 0.8f,
            // Right
            0.5f, 0f, 0.5f, 0.8f, 0.6f, 0f, 0.5f, 0f, -0.5f, 0.8f, 0.6f, 0f, 0f, 1f, 0f, 0.8f, 0.6f, 0f,
            // Back
            0.5f, 0f, -0.5f, 0f, 0.6f, -0.8f, -0.5f, 0f, -0.5f, 0f, 0.6f, -0.8f, 0f, 1f, 0f, 0f, 0.6f, -0.8f,
            // Left
            -0.5f, 0f, -0.5f, -0.8f, 0.6f, 0f, -0.5f, 0f, 0.5f, -0.8f, 0.6f, 0f, 0f, 1f, 0f, -0.8f, 0.6f, 0f
        )
        return MeshGeometry(v)
    }

    private fun buildCone(segments: Int): MeshGeometry {
        val verts = ArrayList<Float>(segments * 18)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val x0 = cos(a0)
            val z0 = sin(a0)
            val x1 = cos(a1)
            val z1 = sin(a1)
            val nx = cos((a0 + a1) * 0.5f) * 0.85f
            val nz = sin((a0 + a1) * 0.5f) * 0.85f
            val ny = 0.52f
            verts += listOf(x0, -0.5f, z0, nx, ny, nz, x1, -0.5f, z1, nx, ny, nz, 0f, 0.5f, 0f, nx, ny, nz)
        }
        return MeshGeometry(verts.toFloatArray())
    }

    private fun buildCylinder(segments: Int): MeshGeometry {
        val verts = ArrayList<Float>(segments * 36)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val x0 = cos(a0)
            val z0 = sin(a0)
            val x1 = cos(a1)
            val z1 = sin(a1)
            val nx = cos((a0 + a1) * 0.5f)
            val nz = sin((a0 + a1) * 0.5f)
            verts += listOf(
                x0, -0.5f, z0, nx, 0f, nz, x1, -0.5f, z1, nx, 0f, nz, x1, 0.5f, z1, nx, 0f, nz,
                x0, -0.5f, z0, nx, 0f, nz, x1, 0.5f, z1, nx, 0f, nz, x0, 0.5f, z0, nx, 0f, nz
            )
        }
        return MeshGeometry(verts.toFloatArray())
    }

    private fun buildDisc(segments: Int): MeshGeometry {
        val verts = ArrayList<Float>(segments * 18)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            verts += listOf(
                0f, 0f, 0f, 0f, 1f, 0f,
                cos(a0), 0f, sin(a0), 0f, 1f, 0f,
                cos(a1), 0f, sin(a1), 0f, 1f, 0f
            )
        }
        return MeshGeometry(verts.toFloatArray())
    }
}
