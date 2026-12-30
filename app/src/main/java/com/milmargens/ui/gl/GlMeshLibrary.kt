package com.milmargens.ui.gl

import android.opengl.GLES30
import com.milmargens.sim.ArchitecturalStyle
import com.milmargens.sim.StructureType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

internal enum class MeshKind {
    PLAZA,
    HOUSE_L1,
    HOUSE_L2,
    HOUSE_L3,
    GARDEN,
    WELL,
    GRANARY,
    WORKSHOP,
    MARKET,
    FORGE,
    QUARRY,
    SCHOOL_LIBRARY,
    CLINIC,
    TAVERN,
    TOWER_GUARD,
    DOCK_BRIDGE,
    MONUMENT_LIGHTHOUSE,
    MONUMENT_GRAND,
    SCAFFOLD,
    ROAD_SLAB,
    TREE_PINE,
    TREE_OAK,
    TREE_ORCHARD,
    VILLAGER,
    BOAT,
    SQUAD,
    FAUNA,
    RING_CURSOR,
    CLOUD_PUFF,
    HOUSE_HIGHLAND,
    HOUSE_MERCANTILE,
    HOUSE_BOREAL,
    PLAZA_HIGHLAND,
    PLAZA_MERCANTILE,
    PLAZA_BOREAL,
    VOLCANO_CONE,
    CARAVAN,
    STAFF,
    CRAFT_HAT
}

internal class GpuMesh(
    val vbo: Int,
    val ibo: Int,
    val indexCount: Int
)

/**
 * Procedural handcrafted 3D Low-Poly / Diorama Mesh Library.
 * Each vertex stores 10 floats: pos(3) + normal(3) + colorRGB(3) + matFlag(1).
 *   matFlag = 0.0f -> static albedo color
 *   matFlag = 0.5f -> tinted with per-instance accent color (faction banner, villager outfit, roof accent)
 *   matFlag = 1.0f -> emissive window / lantern / molten hearth (glows warmly at dusk!)
 */
internal class GlMeshLibrary {
    private val meshes = HashMap<MeshKind, GpuMesh>()

    fun buildAll() {
        meshes.clear()
        MeshKind.entries.forEach { kind ->
            val b = MeshBuilder()
            populateMesh(kind, b)
            meshes[kind] = b.upload()
        }
    }

    fun get(kind: MeshKind): GpuMesh? = meshes[kind]

    fun meshForStructure(type: StructureType, level: Int, isComplete: Boolean,
        style: ArchitecturalStyle = ArchitecturalStyle.RIVERINE): MeshKind {
        if (!isComplete) return MeshKind.SCAFFOLD
        return when (type) {
            StructureType.PLAZA -> when (style) {
                ArchitecturalStyle.HIGHLAND -> MeshKind.PLAZA_HIGHLAND
                ArchitecturalStyle.MERCANTILE -> MeshKind.PLAZA_MERCANTILE
                ArchitecturalStyle.BOREAL -> MeshKind.PLAZA_BOREAL
                ArchitecturalStyle.RIVERINE -> MeshKind.PLAZA
            }
            StructureType.HOUSE -> when {
                style == ArchitecturalStyle.HIGHLAND -> MeshKind.HOUSE_HIGHLAND
                style == ArchitecturalStyle.MERCANTILE -> MeshKind.HOUSE_MERCANTILE
                style == ArchitecturalStyle.BOREAL -> MeshKind.HOUSE_BOREAL
                level >= 3 -> MeshKind.HOUSE_L3
                level == 2 -> MeshKind.HOUSE_L2
                else -> MeshKind.HOUSE_L1
            }
            StructureType.GARDEN, StructureType.CORRAL -> MeshKind.GARDEN
            StructureType.WELL, StructureType.CISTERN -> MeshKind.WELL
            StructureType.GRANARY -> MeshKind.GRANARY
            StructureType.WORKSHOP, StructureType.FOREST_CAMP -> MeshKind.WORKSHOP
            StructureType.MARKET -> MeshKind.MARKET
            StructureType.MINE_FORGE -> MeshKind.FORGE
            StructureType.QUARRY -> MeshKind.QUARRY
            StructureType.SCHOOL, StructureType.TRADE_SCHOOL, StructureType.LIBRARY -> MeshKind.SCHOOL_LIBRARY
            StructureType.CLINIC -> MeshKind.CLINIC
            StructureType.TAVERN -> MeshKind.TAVERN
            StructureType.GUARD_POST, StructureType.PALISADE -> MeshKind.TOWER_GUARD
            StructureType.DOCK, StructureType.BRIDGE, StructureType.FISHERY, StructureType.CUSTOMS_FERRY -> MeshKind.DOCK_BRIDGE
            StructureType.MONUMENT_LIGHTHOUSE -> MeshKind.MONUMENT_LIGHTHOUSE
            StructureType.MONUMENT_ACADEMY, StructureType.MONUMENT_FLOODGATE, StructureType.MONUMENT_BRIDGE -> MeshKind.MONUMENT_GRAND
            StructureType.ROAD, StructureType.LEVEE -> MeshKind.ROAD_SLAB
        }
    }

    fun release() {
        val ids = mutableListOf<Int>()
        meshes.values.forEach {
            ids += it.vbo
            ids += it.ibo
        }
        if (ids.isNotEmpty()) GLES30.glDeleteBuffers(ids.size, ids.toIntArray(), 0)
        meshes.clear()
    }

    private fun populateMesh(kind: MeshKind, b: MeshBuilder) {
        when (kind) {
            MeshKind.HOUSE_HIGHLAND -> {
                b.addBox(0f, 0.55f, 0f, 1.16f, 1.12f, 0.96f, 0.54f, 0.58f, 0.63f)
                b.addBox(0f, 0.32f, 0f, 1.22f, 0.19f, 1.02f, 0.38f, 0.41f, 0.47f)
                b.addGableRoof(0f, 1.10f, 0f, 1.24f, 0.87f, 1.08f, 0.26f, 0.32f, 0.42f)
                b.addBox(0.34f, 1.65f, -0.18f, 0.18f, 0.53f, 0.20f, 0.54f, 0.58f, 0.63f)
                b.addBox(-0.30f, 0.78f, 0.49f, 0.19f, 0.23f, 0.04f, 0.96f, 0.79f, 0.43f, 1f)
            }
            MeshKind.HOUSE_MERCANTILE -> {
                b.addBox(0f, 0.43f, 0f, 1.32f, 0.80f, 1.14f, 0.90f, 0.69f, 0.38f)
                b.addCylinder(0f, 0.83f, 0f, 0.58f, 0.47f, 0.24f, 10, 0.19f, 0.60f, 0.57f)
                b.addCylinder(0f, 1.07f, 0f, 0.47f, 0.23f, 0.28f, 10, 0.21f, 0.67f, 0.63f)
                b.addCylinder(0f, 1.35f, 0f, 0.23f, 0.025f, 0.22f, 10, 0.28f, 0.75f, 0.68f)
                for (x in floatArrayOf(-0.42f, 0.42f)) {
                    b.addBox(x, 0.35f, 0.66f, 0.14f, 0.66f, 0.18f, 0.96f, 0.77f, 0.46f)
                }
                b.addBox(0f, 0.36f, 0.58f, 0.38f, 0.52f, 0.03f, 0.53f, 0.35f, 0.24f)
                b.addBox(0f, 0.69f, 0.63f, 1.05f, 0.10f, 0.25f, 0.36f, 0.71f, 0.64f, 0.5f)
            }
            MeshKind.HOUSE_BOREAL -> {
                b.addBox(0f, 0.16f, 0f, 1.14f, 0.30f, 1.22f, 0.34f, 0.22f, 0.14f)
                b.addGableRoof(0f, 0.32f, 0f, 1.28f, 0.88f, 1.44f, 0.65f, 0.59f, 0.40f)
                b.addBox(0f, 0.52f, 0.72f, 0.20f, 0.62f, 0.05f, 0.29f, 0.21f, 0.15f)
                b.addBox(-0.26f, 0.31f, 0.72f, 0.12f, 0.14f, 0.05f, 0.91f, 0.66f, 0.32f, 1f)
            }
            MeshKind.PLAZA_HIGHLAND -> {
                // Highland slate citadel keep with corner bastions & glowing braziers
                b.addBox(0f, -0.06f, 0f, 1.66f, 0.54f, 1.66f, 0.40f, 0.43f, 0.48f)
                b.addBox(0f, 0.56f, 0f, 1.12f, 0.82f, 1.12f, 0.56f, 0.60f, 0.66f)
                b.addPyramid(0f, 0.97f, 0f, 1.24f, 0.72f, 0.24f, 0.30f, 0.40f)
                for (sx in listOf(-0.62f, 0.62f)) for (sz in listOf(-0.62f, 0.62f)) {
                    b.addBox(sx, 0.48f, sz, 0.28f, 0.72f, 0.28f, 0.48f, 0.52f, 0.58f)
                    b.addBox(sx, 0.90f, sz, 0.16f, 0.16f, 0.16f, 1.0f, 0.74f, 0.30f, matFlag = 1.0f)
                }
                b.addBox(0.54f, 1.25f, -0.54f, 0.05f, 1.45f, 0.05f, 0.36f, 0.36f, 0.40f)
                b.addBox(0.77f, 1.72f, -0.54f, 0.42f, 0.28f, 0.05f, 0.92f, 0.92f, 0.92f, matFlag = 0.5f)
            }
            MeshKind.PLAZA_MERCANTILE -> {
                // Ochre-and-turquoise domed bazaar court with corner minarets
                b.addBox(0f, -0.06f, 0f, 1.66f, 0.48f, 1.66f, 0.84f, 0.68f, 0.40f)
                b.addBox(0f, 0.48f, 0f, 1.24f, 0.66f, 1.24f, 0.93f, 0.76f, 0.46f)
                b.addDome(0f, 0.81f, 0f, 0.58f, 0.68f, 12, 0.18f, 0.66f, 0.62f, matFlag = 0.5f)
                b.addPyramid(0f, 1.49f, 0f, 0.16f, 0.32f, 1.0f, 0.86f, 0.36f, matFlag = 1.0f)
                for (sx in listOf(-0.64f, 0.64f)) for (sz in listOf(-0.64f, 0.64f)) {
                    b.addCylinder(sx, 0.18f, sz, 0.10f, 0.08f, 0.96f, 8, 0.92f, 0.78f, 0.50f)
                    b.addBox(sx, 1.20f, sz, 0.15f, 0.15f, 0.15f, 1.0f, 0.84f, 0.38f, matFlag = 1.0f)
                }
            }
            MeshKind.PLAZA_BOREAL -> {
                // Boreal dark-pine hearth ring with runic timber totems & central bonfire
                b.addCylinder(0f, -0.08f, 0f, 0.92f, 0.86f, 0.36f, 10, 0.38f, 0.28f, 0.20f)
                b.addCylinder(0f, 0.28f, 0f, 0.38f, 0.32f, 0.18f, 8, 0.30f, 0.28f, 0.28f)
                b.addCone(0f, 0.44f, 0f, 0.28f, 0.56f, 8, 1.0f, 0.54f, 0.14f, matFlag = 1.0f)
                for (i in 0 until 6) {
                    val ang = i * (PI.toFloat() / 3f)
                    val px = cos(ang) * 0.68f
                    val pz = sin(ang) * 0.68f
                    b.addBox(px, 0.62f, pz, 0.11f, 0.92f, 0.11f, 0.34f, 0.22f, 0.14f)
                }
                b.addBox(0.56f, 1.15f, -0.40f, 0.05f, 1.38f, 0.05f, 0.38f, 0.24f, 0.15f)
                b.addBox(0.78f, 1.58f, -0.40f, 0.40f, 0.28f, 0.05f, 0.90f, 0.90f, 0.90f, matFlag = 0.5f)
            }
            MeshKind.VOLCANO_CONE -> {
                // Dark basalt volcanic cone with jagged caldera rim & molten magma pool
                b.addCylinder(0f, -0.18f, 0f, 1.48f, 0.72f, 1.12f, 10, 0.22f, 0.20f, 0.20f)
                b.addCylinder(0f, 0.90f, 0f, 0.74f, 0.54f, 0.36f, 10, 0.30f, 0.24f, 0.22f)
                b.addCylinder(0f, 1.16f, 0f, 0.44f, 0.44f, 0.12f, 10, 1.0f, 0.36f, 0.06f, matFlag = 1.0f)
            }
            MeshKind.CARAVAN -> {
                b.addBox(0f, 0.45f, 0f, 0.72f, 0.28f, 1.10f, 0.48f, 0.26f, 0.12f)
                b.addGableRoof(0f, 0.61f, 0f, 0.82f, 0.42f, 1.16f, 0.90f, 0.78f, 0.55f)
                for (x in floatArrayOf(-0.40f, 0.40f)) for (z in floatArrayOf(-0.39f, 0.39f)) {
                    b.addBox(x, 0.24f, z, 0.12f, 0.44f, 0.39f, 0.38f, 0.25f, 0.15f)
                }
                b.addBox(0f, 0.42f, 0.93f, 0.31f, 0.38f, 0.65f, 0.44f, 0.34f, 0.23f)
                b.addBox(0f, 0.58f, 1.25f, 0.20f, 0.35f, 0.20f, 0.40f, 0.30f, 0.21f)
            }
            MeshKind.STAFF -> {
                b.addBox(0f, 0.38f, 0f, 0.045f, 0.8f, 0.045f, 0.53f, 0.33f, 0.17f)
                b.addBox(0f, 0.81f, 0f, 0.09f, 0.09f, 0.09f, 0.76f, 0.57f, 0.29f)
            }
            MeshKind.CRAFT_HAT -> {
                b.addCylinder(0f, 0f, 0f, 0.30f, 0.30f, 0.045f, 8, 0.75f, 0.57f, 0.33f)
                b.addCylinder(0f, 0.04f, 0f, 0.19f, 0.13f, 0.17f, 8, 0.74f, 0.53f, 0.29f, 0.5f)
            }
            MeshKind.PLAZA -> {
                // Grand stepped civic stone plaza + terraced stone skirt + central obelisk + glowing lantern crown
                b.addBox(0f, -0.08f, 0f, 1.62f, 0.56f, 1.62f, 0.62f, 0.60f, 0.54f)
                b.addBox(0f, 0.14f, 0f, 1.55f, 0.28f, 1.55f, 0.80f, 0.77f, 0.68f)
                b.addBox(0f, 0.34f, 0f, 1.15f, 0.16f, 1.15f, 0.88f, 0.84f, 0.74f)
                b.addCylinder(0f, 0.42f, 0f, 0.24f, 0.14f, 1.35f, 8, 0.92f, 0.89f, 0.80f)
                b.addPyramid(0f, 1.77f, 0f, 0.26f, 0.42f, 0.98f, 0.80f, 0.26f, matFlag = 1.0f)
                // 4 corner glowing civic lanterns
                for (sx in listOf(-0.62f, 0.62f)) for (sz in listOf(-0.62f, 0.62f)) {
                    b.addBox(sx, 0.56f, sz, 0.08f, 0.46f, 0.08f, 0.26f, 0.23f, 0.20f)
                    b.addBox(sx, 0.86f, sz, 0.16f, 0.16f, 0.16f, 1.0f, 0.82f, 0.35f, matFlag = 1.0f)
                }
                // Faction banner
                b.addBox(0.55f, 1.15f, -0.55f, 0.05f, 1.45f, 0.05f, 0.46f, 0.34f, 0.22f)
                b.addBox(0.78f, 1.62f, -0.55f, 0.42f, 0.28f, 0.05f, 0.9f, 0.9f, 0.9f, matFlag = 0.5f)
            }

            MeshKind.HOUSE_L1 -> {
                // Cozy Timber Cottage with deep stone plinth, steep terracotta gable roof & chimney
                b.addBox(0f, -0.06f, 0f, 1.02f, 0.44f, 0.98f, 0.56f, 0.54f, 0.50f)
                b.addBox(0f, 0.48f, 0f, 0.86f, 0.64f, 0.80f, 0.78f, 0.64f, 0.46f)
                b.addGableRoof(0f, 0.80f, 0f, 1.04f, 0.58f, 0.96f, 0.76f, 0.34f, 0.22f)
                b.addBox(0.24f, 1.08f, -0.18f, 0.16f, 0.52f, 0.16f, 0.56f, 0.50f, 0.46f)
                // Warm dusk window + door
                b.addBox(0f, 0.34f, 0.41f, 0.20f, 0.32f, 0.04f, 0.42f, 0.26f, 0.15f)
                b.addBox(0.26f, 0.52f, 0.41f, 0.16f, 0.16f, 0.04f, 0.98f, 0.82f, 0.42f, matFlag = 1.0f)
            }

            MeshKind.HOUSE_L2 -> {
                // Casa Caiada: bright whitewashed walls, deep stone terrace, dark oak beams, terracotta roof
                b.addBox(0f, -0.06f, 0f, 1.16f, 0.52f, 1.10f, 0.60f, 0.57f, 0.52f)
                b.addBox(0f, 0.58f, 0f, 0.98f, 0.78f, 0.92f, 0.96f, 0.93f, 0.86f)
                // Dark timber corner beams
                for (sx in listOf(-0.48f, 0.48f)) for (sz in listOf(-0.45f, 0.45f)) {
                    b.addBox(sx, 0.58f, sz, 0.09f, 0.78f, 0.09f, 0.44f, 0.28f, 0.17f)
                }
                b.addGableRoof(0f, 0.97f, 0f, 1.18f, 0.66f, 1.10f, 0.80f, 0.32f, 0.20f)
                b.addBox(-0.30f, 1.28f, -0.22f, 0.18f, 0.56f, 0.18f, 0.64f, 0.55f, 0.48f)
                // Glowing windows front & side
                b.addBox(-0.26f, 0.62f, 0.47f, 0.18f, 0.20f, 0.04f, 1.0f, 0.84f, 0.40f, matFlag = 1.0f)
                b.addBox(0.26f, 0.62f, 0.47f, 0.18f, 0.20f, 0.04f, 1.0f, 0.84f, 0.40f, matFlag = 1.0f)
                b.addBox(0.50f, 0.62f, 0f, 0.04f, 0.20f, 0.22f, 1.0f, 0.84f, 0.40f, matFlag = 1.0f)
            }

            MeshKind.HOUSE_L3 -> {
                // Sobrado Ribeirinho: grand 2-story whitewashed estate with terraced stone foundation
                b.addBox(0f, -0.06f, 0f, 1.30f, 0.60f, 1.22f, 0.58f, 0.56f, 0.52f)
                b.addBox(0f, 0.60f, 0f, 1.08f, 0.72f, 1.02f, 0.94f, 0.89f, 0.78f)
                b.addBox(0f, 1.26f, 0f, 1.18f, 0.66f, 1.08f, 0.98f, 0.96f, 0.90f)
                // Timber upper balcony overhang
                b.addBox(0f, 1.00f, 0.60f, 0.96f, 0.14f, 0.22f, 0.48f, 0.30f, 0.18f)
                b.addGableRoof(0f, 1.59f, 0f, 1.34f, 0.74f, 1.24f, 0.24f, 0.56f, 0.56f, matFlag = 0.5f)
                b.addBox(0.36f, 1.92f, -0.24f, 0.20f, 0.64f, 0.20f, 0.68f, 0.62f, 0.56f)
                // Lit upper & lower windows
                for (wx in listOf(-0.32f, 0.32f)) {
                    b.addBox(wx, 0.62f, 0.52f, 0.18f, 0.22f, 0.04f, 1.0f, 0.84f, 0.40f, matFlag = 1.0f)
                    b.addBox(wx, 1.28f, 0.55f, 0.20f, 0.22f, 0.04f, 1.0f, 0.84f, 0.40f, matFlag = 1.0f)
                }
            }

            MeshKind.GARDEN -> {
                // Raised tilled earth bed + lush crop rows + timber fence posts
                b.addBox(0f, 0.07f, 0f, 1.24f, 0.14f, 1.24f, 0.44f, 0.30f, 0.18f)
                for (rz in listOf(-0.36f, 0f, 0.36f)) {
                    b.addBox(0f, 0.21f, rz, 1.04f, 0.18f, 0.20f, 0.32f, 0.70f, 0.24f)
                    b.addBox(0.22f, 0.32f, rz, 0.14f, 0.10f, 0.14f, 0.96f, 0.74f, 0.22f)
                }
                for (sx in listOf(-0.58f, 0.58f)) for (sz in listOf(-0.58f, 0.58f)) {
                    b.addBox(sx, 0.24f, sz, 0.07f, 0.34f, 0.07f, 0.56f, 0.38f, 0.22f)
                }
            }

            MeshKind.WELL -> {
                b.addCylinder(0f, 0f, 0f, 0.46f, 0.44f, 0.46f, 10, 0.72f, 0.70f, 0.66f)
                b.addCylinder(0f, 0.38f, 0f, 0.34f, 0.34f, 0.10f, 10, 0.18f, 0.64f, 0.82f)
                b.addBox(-0.36f, 0.74f, 0f, 0.08f, 0.66f, 0.08f, 0.48f, 0.32f, 0.18f)
                b.addBox(0.36f, 0.74f, 0f, 0.08f, 0.66f, 0.08f, 0.48f, 0.32f, 0.18f)
                b.addGableRoof(0f, 1.04f, 0f, 0.94f, 0.38f, 0.76f, 0.74f, 0.36f, 0.22f)
            }

            MeshKind.GRANARY -> {
                // Twin banded cylindrical grain silos + conical terracotta roofs
                b.addBox(0f, 0.08f, 0f, 1.32f, 0.16f, 0.92f, 0.62f, 0.60f, 0.55f)
                for (sx in listOf(-0.34f, 0.34f)) {
                    b.addCylinder(sx, 0.16f, 0f, 0.32f, 0.32f, 1.12f, 10, 0.88f, 0.80f, 0.62f)
                    b.addCylinder(sx, 0.52f, 0f, 0.34f, 0.34f, 0.08f, 10, 0.48f, 0.32f, 0.18f)
                    b.addCylinder(sx, 0.92f, 0f, 0.34f, 0.34f, 0.08f, 10, 0.48f, 0.32f, 0.18f)
                    b.addCone(sx, 1.28f, 0f, 0.40f, 0.48f, 10, 0.78f, 0.36f, 0.22f)
                }
            }

            MeshKind.WORKSHOP -> {
                b.addBox(0f, 0.10f, 0f, 1.22f, 0.20f, 1.06f, 0.58f, 0.55f, 0.50f)
                b.addBox(0f, 0.56f, 0f, 1.06f, 0.74f, 0.90f, 0.82f, 0.66f, 0.46f)
                b.addGableRoof(0f, 0.93f, 0f, 1.24f, 0.54f, 1.08f, 0.54f, 0.38f, 0.26f)
                // Side lumber stack + awning
                b.addBox(0.56f, 0.30f, 0.10f, 0.28f, 0.26f, 0.66f, 0.66f, 0.44f, 0.24f)
                b.addBox(0f, 0.50f, 0.46f, 0.34f, 0.22f, 0.04f, 1.0f, 0.82f, 0.42f, matFlag = 1.0f)
            }

            MeshKind.MARKET -> {
                // Grand striped saffron-and-cream bazaar pavilion with faction banner
                b.addBox(0f, 0.09f, 0f, 1.48f, 0.18f, 1.36f, 0.76f, 0.72f, 0.62f)
                // Corner wooden posts
                for (sx in listOf(-0.60f, 0.60f)) for (sz in listOf(-0.54f, 0.54f)) {
                    b.addBox(sx, 0.52f, sz, 0.08f, 0.72f, 0.08f, 0.48f, 0.30f, 0.18f)
                }
                // Striped canopy roof
                b.addPyramid(0f, 0.86f, 0f, 1.54f, 0.58f, 0.96f, 0.72f, 0.18f)
                b.addPyramid(0f, 0.96f, 0f, 1.10f, 0.46f, 0.98f, 0.94f, 0.84f)
                // Crates & warm lantern
                b.addBox(-0.28f, 0.30f, 0.16f, 0.36f, 0.24f, 0.32f, 0.86f, 0.42f, 0.22f)
                b.addBox(0.28f, 0.30f, -0.14f, 0.34f, 0.24f, 0.34f, 0.28f, 0.68f, 0.38f)
                b.addBox(0f, 0.78f, 0f, 0.22f, 0.22f, 0.22f, 1.0f, 0.84f, 0.38f, matFlag = 1.0f)
            }

            MeshKind.FORGE -> {
                // Dark basalt smithy + glowing molten orange hearth + tall brick furnace chimney!
                b.addBox(0f, 0.12f, 0f, 1.30f, 0.24f, 1.16f, 0.38f, 0.39f, 0.42f)
                b.addBox(-0.10f, 0.60f, 0f, 0.96f, 0.76f, 0.94f, 0.48f, 0.46f, 0.46f)
                b.addGableRoof(-0.10f, 0.98f, 0f, 1.14f, 0.50f, 1.08f, 0.30f, 0.32f, 0.38f)
                // Tall furnace stack
                b.addBox(0.42f, 0.96f, -0.24f, 0.34f, 1.64f, 0.34f, 0.52f, 0.32f, 0.26f)
                // Glowing molten hearth mouth!
                b.addBox(0.42f, 0.44f, 0.24f, 0.32f, 0.34f, 0.32f, 1.0f, 0.44f, 0.10f, matFlag = 1.0f)
            }

            MeshKind.QUARRY -> {
                b.addBox(0f, 0.14f, 0f, 1.38f, 0.28f, 1.32f, 0.72f, 0.70f, 0.66f)
                b.addBox(-0.26f, 0.42f, -0.22f, 0.64f, 0.36f, 0.60f, 0.82f, 0.80f, 0.76f)
                // Timber derrick crane
                b.addBox(0.32f, 0.76f, 0.24f, 0.10f, 1.16f, 0.10f, 0.52f, 0.34f, 0.18f)
                b.addBox(0.06f, 1.24f, 0.24f, 0.78f, 0.09f, 0.09f, 0.52f, 0.34f, 0.18f)
                b.addBox(-0.22f, 0.92f, 0.24f, 0.26f, 0.24f, 0.26f, 0.88f, 0.86f, 0.82f)
            }

            MeshKind.SCHOOL_LIBRARY -> {
                // Classical ivory hall + stone terrace + teal/gold dome
                b.addBox(0f, -0.06f, 0f, 1.48f, 0.60f, 1.28f, 0.66f, 0.64f, 0.58f)
                b.addBox(0f, 0.66f, 0f, 1.24f, 0.86f, 1.04f, 0.96f, 0.94f, 0.88f)
                b.addCylinder(0f, 1.09f, 0f, 0.50f, 0.48f, 0.24f, 12, 0.90f, 0.86f, 0.76f)
                b.addDome(0f, 1.32f, 0f, 0.50f, 0.54f, 12, 0.12f, 0.58f, 0.56f, matFlag = 0.5f)
                b.addBox(0f, 0.68f, 0.54f, 0.36f, 0.36f, 0.04f, 1.0f, 0.85f, 0.42f, matFlag = 1.0f)
            }

            MeshKind.CLINIC -> {
                b.addBox(0f, -0.06f, 0f, 1.30f, 0.52f, 1.16f, 0.64f, 0.64f, 0.62f)
                b.addBox(0f, 0.58f, 0f, 1.10f, 0.76f, 0.96f, 0.98f, 0.98f, 0.96f)
                b.addPyramid(0f, 0.96f, 0f, 1.28f, 0.58f, 0.14f, 0.66f, 0.48f)
                b.addBox(0f, 1.56f, 0f, 0.28f, 0.08f, 0.10f, 0.16f, 0.84f, 0.58f, matFlag = 1.0f)
                b.addBox(0f, 1.56f, 0f, 0.10f, 0.08f, 0.28f, 0.16f, 0.84f, 0.58f, matFlag = 1.0f)
            }

            MeshKind.TAVERN -> {
                b.addBox(0f, -0.06f, 0f, 1.36f, 0.52f, 1.16f, 0.52f, 0.48f, 0.44f)
                b.addBox(0f, 0.60f, 0f, 1.14f, 0.82f, 0.96f, 0.88f, 0.74f, 0.54f)
                b.addGableRoof(0f, 1.01f, 0f, 1.34f, 0.64f, 1.14f, 0.68f, 0.26f, 0.20f)
                b.addBox(0.68f, 0.82f, 0.26f, 0.18f, 0.22f, 0.18f, 1.0f, 0.76f, 0.24f, matFlag = 1.0f)
                b.addBox(0f, 0.56f, 0.49f, 0.56f, 0.24f, 0.04f, 1.0f, 0.78f, 0.30f, matFlag = 1.0f)
            }

            MeshKind.TOWER_GUARD -> {
                b.addBox(0f, -0.06f, 0f, 1.02f, 0.68f, 1.02f, 0.52f, 0.53f, 0.56f)
                b.addBox(0f, 0.96f, 0f, 0.74f, 1.38f, 0.74f, 0.70f, 0.71f, 0.74f)
                b.addBox(0f, 1.70f, 0f, 0.92f, 0.22f, 0.92f, 0.62f, 0.64f, 0.68f)
                for (sx in listOf(-0.36f, 0.36f)) for (sz in listOf(-0.36f, 0.36f)) {
                    b.addBox(sx, 1.88f, sz, 0.20f, 0.18f, 0.20f, 0.74f, 0.75f, 0.78f)
                }
                b.addBox(0f, 2.26f, 0f, 0.05f, 0.85f, 0.05f, 0.45f, 0.32f, 0.20f)
                b.addBox(0.24f, 2.48f, 0f, 0.44f, 0.26f, 0.05f, 0.9f, 0.9f, 0.9f, matFlag = 0.5f)
            }

            MeshKind.DOCK_BRIDGE -> {
                // Heavy timber piers + wooden deck + lantern bollard
                b.addBox(0f, 0.38f, 0f, 1.18f, 0.16f, 1.18f, 0.66f, 0.46f, 0.26f)
                for (sx in listOf(-0.46f, 0.46f)) for (sz in listOf(-0.46f, 0.46f)) {
                    b.addCylinder(sx, -0.35f, sz, 0.09f, 0.09f, 0.85f, 6, 0.42f, 0.28f, 0.16f)
                }
                b.addBox(0.46f, 0.62f, 0.46f, 0.14f, 0.14f, 0.14f, 1.0f, 0.80f, 0.34f, matFlag = 1.0f)
            }

            MeshKind.MONUMENT_LIGHTHOUSE -> {
                b.addCylinder(0f, 0f, 0f, 0.72f, 0.62f, 0.40f, 12, 0.66f, 0.64f, 0.60f)
                b.addCylinder(0f, 0.40f, 0f, 0.52f, 0.38f, 1.15f, 12, 0.96f, 0.95f, 0.92f)
                b.addCylinder(0f, 1.55f, 0f, 0.38f, 0.32f, 0.65f, 12, 0.84f, 0.22f, 0.18f)
                b.addCylinder(0f, 2.20f, 0f, 0.34f, 0.34f, 0.45f, 12, 1.0f, 0.90f, 0.45f, matFlag = 1.0f)
                b.addCone(0f, 2.65f, 0f, 0.42f, 0.52f, 12, 0.88f, 0.70f, 0.20f)
            }

            MeshKind.MONUMENT_GRAND -> {
                // Monumental stepped marble & gold temple / academy / great floodgate
                b.addBox(0f, 0.18f, 0f, 1.85f, 0.36f, 1.65f, 0.82f, 0.80f, 0.74f)
                b.addBox(0f, 0.78f, 0f, 1.48f, 0.88f, 1.32f, 0.95f, 0.93f, 0.88f)
                b.addCylinder(0f, 1.22f, 0f, 0.68f, 0.64f, 0.34f, 14, 0.88f, 0.84f, 0.72f)
                b.addDome(0f, 1.56f, 0f, 0.66f, 0.76f, 14, 0.96f, 0.76f, 0.22f)
                b.addPyramid(0f, 2.30f, 0f, 0.22f, 0.42f, 1.0f, 0.90f, 0.45f, matFlag = 1.0f)
            }

            MeshKind.SCAFFOLD -> {
                b.addBox(0f, 0.08f, 0f, 1.06f, 0.16f, 1.06f, 0.62f, 0.56f, 0.46f)
                for (sx in listOf(-0.44f, 0.44f)) for (sz in listOf(-0.44f, 0.44f)) {
                    b.addBox(sx, 0.52f, sz, 0.08f, 0.92f, 0.08f, 0.72f, 0.52f, 0.28f)
                }
                b.addBox(0f, 0.48f, 0f, 0.96f, 0.08f, 0.96f, 0.78f, 0.60f, 0.34f)
                b.addBox(0f, 0.84f, 0f, 0.92f, 0.08f, 0.92f, 0.78f, 0.60f, 0.34f)
            }

            MeshKind.ROAD_SLAB -> {
                b.addBox(0f, 0.06f, 0f, 1.04f, 0.12f, 1.04f, 0.76f, 0.72f, 0.64f)
            }

            MeshKind.TREE_PINE -> {
                b.addCylinder(0f, 0f, 0f, 0.11f, 0.08f, 0.48f, 6, 0.45f, 0.28f, 0.16f)
                b.addCone(0f, 0.36f, 0f, 0.50f, 0.66f, 7, 0.14f, 0.42f, 0.24f)
                b.addCone(0f, 0.78f, 0f, 0.40f, 0.62f, 7, 0.18f, 0.50f, 0.28f)
                b.addCone(0f, 1.18f, 0f, 0.28f, 0.52f, 7, 0.22f, 0.58f, 0.32f)
            }

            MeshKind.TREE_OAK -> {
                b.addCylinder(0f, 0f, 0f, 0.12f, 0.09f, 0.58f, 6, 0.48f, 0.30f, 0.18f)
                b.addDome(0f, 0.56f, 0f, 0.48f, 0.54f, 8, 0.24f, 0.56f, 0.26f, matFlag = 0.5f)
                b.addDome(0.24f, 0.66f, 0.14f, 0.32f, 0.36f, 7, 0.30f, 0.64f, 0.28f, matFlag = 0.5f)
                b.addDome(-0.22f, 0.62f, -0.14f, 0.30f, 0.34f, 7, 0.20f, 0.50f, 0.24f, matFlag = 0.5f)
            }

            MeshKind.TREE_ORCHARD -> {
                b.addCylinder(0f, 0f, 0f, 0.10f, 0.08f, 0.50f, 6, 0.50f, 0.32f, 0.20f)
                b.addDome(0f, 0.48f, 0f, 0.46f, 0.48f, 8, 0.34f, 0.64f, 0.28f)
                b.addDome(0.18f, 0.62f, 0.18f, 0.22f, 0.24f, 6, 0.96f, 0.60f, 0.72f)
                b.addDome(-0.18f, 0.58f, -0.16f, 0.20f, 0.22f, 6, 0.98f, 0.80f, 0.32f)
            }

            MeshKind.VILLAGER -> {
                // Expressive 3D miniature citizen: boots + tinted cloak/tunic + arms + warm head + vocation hat!
                b.addBox(-0.08f, 0.12f, 0f, 0.10f, 0.24f, 0.12f, 0.30f, 0.22f, 0.16f)
                b.addBox(0.08f, 0.12f, 0f, 0.10f, 0.24f, 0.12f, 0.30f, 0.22f, 0.16f)
                // Tunic/cloak tinted with resident's outfitHex
                b.addCylinder(0f, 0.22f, 0f, 0.22f, 0.16f, 0.44f, 8, 0.9f, 0.9f, 0.9f, matFlag = 0.5f)
                // Belt & golden buckle
                b.addCylinder(0f, 0.40f, 0f, 0.20f, 0.20f, 0.07f, 8, 0.36f, 0.24f, 0.14f)
                // Head (warm skin tone)
                b.addDome(0f, 0.64f, 0f, 0.18f, 0.24f, 8, 0.94f, 0.77f, 0.62f)
                b.addCylinder(0f, 0.62f, 0f, 0.16f, 0.18f, 0.12f, 8, 0.94f, 0.77f, 0.62f)
                // Crisp sun/craft hat brim + crown
                b.addCylinder(0f, 0.84f, 0f, 0.26f, 0.24f, 0.05f, 8, 0.88f, 0.74f, 0.42f)
                b.addCone(0f, 0.89f, 0f, 0.16f, 0.18f, 8, 0.82f, 0.64f, 0.32f)
            }

            MeshKind.BOAT -> {
                // Curved 3D wooden sailboat with billowing white sail & tinted faction pennant
                b.addBox(0f, 0.16f, 0f, 0.48f, 0.22f, 1.06f, 0.52f, 0.32f, 0.18f)
                b.addPyramid(0f, 0.16f, 0.58f, 0.42f, 0.20f, 0.44f, 0.26f, 0.14f)
                b.addCylinder(0f, 0.26f, 0f, 0.04f, 0.03f, 1.10f, 6, 0.46f, 0.30f, 0.16f)
                b.addBox(0.06f, 0.84f, 0.04f, 0.06f, 0.74f, 0.62f, 0.98f, 0.96f, 0.90f)
                // Faction sail stripe & top pennant
                b.addBox(0.08f, 0.84f, 0.04f, 0.08f, 0.18f, 0.64f, 0.9f, 0.9f, 0.9f, matFlag = 0.5f)
                b.addBox(0f, 1.38f, -0.14f, 0.04f, 0.14f, 0.28f, 0.9f, 0.9f, 0.9f, matFlag = 0.5f)
                // Warm bow lantern
                b.addBox(0f, 0.34f, 0.48f, 0.12f, 0.12f, 0.12f, 1.0f, 0.82f, 0.34f, matFlag = 1.0f)
            }

            MeshKind.SQUAD -> {
                // Formation of 3 armored diorama guards with painted shields, halberds & tall faction war banner!
                val offsets = listOf(0f to 0.24f, -0.32f to -0.20f, 0.32f to -0.20f)
                offsets.forEach { (ox, oz) ->
                    b.addCylinder(ox, 0.06f, oz, 0.18f, 0.15f, 0.48f, 7, 0.56f, 0.60f, 0.66f)
                    b.addDome(ox, 0.52f, oz, 0.15f, 0.18f, 7, 0.78f, 0.82f, 0.86f)
                    // Painted faction shield
                    b.addBox(ox + 0.18f, 0.34f, oz + 0.06f, 0.06f, 0.34f, 0.24f, 0.9f, 0.9f, 0.9f, matFlag = 0.5f)
                    // Raised halberd spear
                    b.addBox(ox - 0.16f, 0.52f, oz, 0.04f, 0.92f, 0.04f, 0.46f, 0.32f, 0.18f)
                }
                // Tall glowing banner pole
                b.addBox(0f, 0.96f, 0f, 0.06f, 1.65f, 0.06f, 0.85f, 0.72f, 0.26f)
                b.addBox(0.30f, 1.56f, 0f, 0.56f, 0.36f, 0.06f, 0.95f, 0.95f, 0.95f, matFlag = 0.5f)
            }

            MeshKind.FAUNA -> {
                b.addBox(0f, 0.20f, 0f, 0.26f, 0.22f, 0.42f, 0.46f, 0.30f, 0.20f, matFlag = 0.5f)
                b.addBox(0f, 0.26f, 0.24f, 0.20f, 0.18f, 0.18f, 0.40f, 0.25f, 0.16f, matFlag = 0.5f)
            }

            MeshKind.RING_CURSOR -> {
                // Segmented glowing 3D torus ring for brush & resident selection!
                val segs = 24
                val outerR = 1.0f
                val innerR = 0.84f
                for (i in 0 until segs) {
                    val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
                    val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
                    val mx = cos((a0 + a1) * 0.5f) * ((outerR + innerR) * 0.5f)
                    val mz = sin((a0 + a1) * 0.5f) * ((outerR + innerR) * 0.5f)
                    b.addBox(mx, 0.10f, mz, 0.26f, 0.14f, 0.26f, 1.0f, 0.84f, 0.30f, matFlag = 0.5f)
                }
            }

            MeshKind.CLOUD_PUFF -> {
                b.addDome(0f, 0f, 0f, 1.6f, 0.85f, 10, 0.98f, 0.99f, 1.0f)
                b.addDome(1.1f, -0.05f, 0.25f, 1.15f, 0.65f, 9, 0.95f, 0.97f, 1.0f)
                b.addDome(-1.05f, -0.05f, -0.20f, 1.10f, 0.60f, 9, 0.95f, 0.97f, 1.0f)
            }
        }
    }

    private class MeshBuilder {
        private val verts = ArrayList<Float>(1024)
        private val indices = ArrayList<Int>(512)

        private fun addVert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float, matFlag: Float): Int {
            val idx = verts.size / 10
            verts.add(x); verts.add(y); verts.add(z)
            verts.add(nx); verts.add(ny); verts.add(nz)
            verts.add(r); verts.add(g); verts.add(b); verts.add(matFlag)
            return idx
        }

        private fun addTri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            r: Float, g: Float, b: Float, matFlag: Float = 0f
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= len; ny /= len; nz /= len
            val i0 = addVert(x0, y0, z0, nx, ny, nz, r, g, b, matFlag)
            val i1 = addVert(x1, y1, z1, nx, ny, nz, r, g, b, matFlag)
            val i2 = addVert(x2, y2, z2, nx, ny, nz, r, g, b, matFlag)
            indices.add(i0); indices.add(i1); indices.add(i2)
        }

        private fun addQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            r: Float, g: Float, b: Float, matFlag: Float = 0f
        ) {
            addTri(x0, y0, z0, x1, y1, z1, x2, y2, z2, r, g, b, matFlag)
            addTri(x0, y0, z0, x2, y2, z2, x3, y3, z3, r, g, b, matFlag)
        }

        fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float, matFlag: Float = 0f) {
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            val x0 = cx - hx; val x1 = cx + hx
            val y0 = cy - hy; val y1 = cy + hy
            val z0 = cz - hz; val z1 = cz + hz
            // Front (+Z)
            addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, matFlag)
            // Back (-Z)
            addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, matFlag)
            // Right (+X)
            addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, matFlag)
            // Left (-X)
            addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, matFlag)
            // Top (+Y)
            addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, matFlag)
        }

        fun addGableRoof(cx: Float, baseY: Float, cz: Float, sx: Float, height: Float, sz: Float, r: Float, g: Float, b: Float, matFlag: Float = 0f) {
            val hx = sx * 0.5f; val hz = sz * 0.5f
            val topY = baseY + height
            // Two sloped sides
            addQuad(cx - hx, baseY, cz + hz, cx + hx, baseY, cz + hz, cx + hx, topY, cz, cx - hx, topY, cz, r, g, b, matFlag)
            addQuad(cx + hx, baseY, cz - hz, cx - hx, baseY, cz - hz, cx - hx, topY, cz, cx + hx, topY, cz, r, g, b, matFlag)
            // Two triangular gables
            addTri(cx + hx, baseY, cz + hz, cx + hx, baseY, cz - hz, cx + hx, topY, cz, r * 0.92f, g * 0.92f, b * 0.92f, matFlag)
            addTri(cx - hx, baseY, cz - hz, cx - hx, baseY, cz + hz, cx - hx, topY, cz, r * 0.92f, g * 0.92f, b * 0.92f, matFlag)
        }

        fun addPyramid(cx: Float, baseY: Float, cz: Float, width: Float, height: Float, r: Float, g: Float, b: Float, matFlag: Float = 0f) {
            val h = width * 0.5f
            val ty = baseY + height
            addTri(cx - h, baseY, cz + h, cx + h, baseY, cz + h, cx, ty, cz, r, g, b, matFlag)
            addTri(cx + h, baseY, cz + h, cx + h, baseY, cz - h, cx, ty, cz, r, g, b, matFlag)
            addTri(cx + h, baseY, cz - h, cx - h, baseY, cz - h, cx, ty, cz, r, g, b, matFlag)
            addTri(cx - h, baseY, cz - h, cx - h, baseY, cz + h, cx, ty, cz, r, g, b, matFlag)
        }

        fun addCone(cx: Float, baseY: Float, cz: Float, radius: Float, height: Float, segs: Int, r: Float, g: Float, b: Float, matFlag: Float = 0f) {
            val ty = baseY + height
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
                val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
                val x0 = cx + cos(a0) * radius; val z0 = cz + sin(a0) * radius
                val x1 = cx + cos(a1) * radius; val z1 = cz + sin(a1) * radius
                addTri(x1, baseY, z1, x0, baseY, z0, cx, ty, cz, r, g, b, matFlag)
            }
        }

        fun addCylinder(cx: Float, baseY: Float, cz: Float, rBot: Float, rTop: Float, height: Float, segs: Int, r: Float, g: Float, b: Float, matFlag: Float = 0f) {
            val ty = baseY + height
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
                val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                addQuad(
                    cx + c1 * rBot, baseY, cz + s1 * rBot,
                    cx + c0 * rBot, baseY, cz + s0 * rBot,
                    cx + c0 * rTop, ty, cz + s0 * rTop,
                    cx + c1 * rTop, ty, cz + s1 * rTop,
                    r, g, b, matFlag
                )
                addTri(cx, ty, cz, cx + c1 * rTop, ty, cz + s1 * rTop, cx + c0 * rTop, ty, cz + s0 * rTop, r, g, b, matFlag)
            }
        }

        fun addDome(cx: Float, baseY: Float, cz: Float, radius: Float, height: Float, segs: Int, r: Float, g: Float, b: Float, matFlag: Float = 0f) {
            val rings = 3
            for (ri in 0 until rings) {
                val p0 = (ri.toFloat() / rings) * (PI.toFloat() * 0.5f)
                val p1 = ((ri + 1).toFloat() / rings) * (PI.toFloat() * 0.5f)
                val rad0 = cos(p0) * radius; val y0 = baseY + sin(p0) * height
                val rad1 = cos(p1) * radius; val y1 = baseY + sin(p1) * height
                for (si in 0 until segs) {
                    val a0 = (si.toFloat() / segs) * 2f * PI.toFloat()
                    val a1 = ((si + 1).toFloat() / segs) * 2f * PI.toFloat()
                    val c0 = cos(a0); val s0 = sin(a0)
                    val c1 = cos(a1); val s1 = sin(a1)
                    if (ri == rings - 1) {
                        addTri(cx + c1 * rad0, y0, cz + s1 * rad0, cx + c0 * rad0, y0, cz + s0 * rad0, cx, baseY + height, cz, r, g, b, matFlag)
                    } else {
                        addQuad(
                            cx + c1 * rad0, y0, cz + s1 * rad0,
                            cx + c0 * rad0, y0, cz + s0 * rad0,
                            cx + c0 * rad1, y1, cz + s0 * rad1,
                            cx + c1 * rad1, y1, cz + s1 * rad1,
                            r, g, b, matFlag
                        )
                    }
                }
            }
        }

        fun upload(): GpuMesh {
            val vArr = FloatArray(verts.size) { verts[it] }
            val iArr = IntArray(indices.size) { indices[it] }
            val ids = IntArray(2)
            GLES30.glGenBuffers(2, ids, 0)

            val vBuf = ByteBuffer.allocateDirect(vArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(vArr)
            vBuf.position(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vArr.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

            val iBuf = ByteBuffer.allocateDirect(iArr.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer().put(iArr)
            iBuf.position(0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ids[1])
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, iArr.size * 4, iBuf, GLES30.GL_STATIC_DRAW)

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
            return GpuMesh(ids[0], ids[1], iArr.size)
        }
    }
}
