package com.example.game.render

import com.example.game.math.Vec3

class TheropodRig(
    val bodySkin: Mesh,
    val bodyClaws: Mesh,
    val neckSkin: Mesh,
    val headSkin: Mesh,
    val headTeeth: Mesh,
    val headEyes: Mesh,
    val jawSkin: Mesh,
    val jawTeeth: Mesh,
    val tailBase: Mesh,
    val tailTip: Mesh,
    val thighLeft: Mesh,
    val thighRight: Mesh,
    val shinFootLeft: Mesh,
    val shinFootRight: Mesh,
    val hipX: Float,
    val hipY: Float,
    val hipZ: Float,
    val kneeOffsetFromHip: Vec3,
    val neckPivot: Vec3,
    val headPivotFromNeck: Vec3,
    val jawPivotFromHead: Vec3,
    val tailBasePivot: Vec3,
    val tailTipPivotFromBase: Vec3
) {
    fun dispose() {
        bodySkin.dispose(); bodyClaws.dispose(); neckSkin.dispose()
        headSkin.dispose(); headTeeth.dispose(); headEyes.dispose()
        jawSkin.dispose(); jawTeeth.dispose()
        tailBase.dispose(); tailTip.dispose()
        thighLeft.dispose(); thighRight.dispose()
        shinFootLeft.dispose(); shinFootRight.dispose()
    }
}

class TrikeRig(
    val bodySkin: Mesh,
    val headSkin: Mesh,
    val headHorns: Mesh,
    val headEyes: Mesh,
    val tailSkin: Mesh,
    val legMesh: Mesh,
    val hornToeClaws: Mesh,
    val headPivot: Vec3,
    val tailPivot: Vec3
) {
    fun dispose() {
        bodySkin.dispose(); headSkin.dispose(); headHorns.dispose()
        headEyes.dispose(); tailSkin.dispose(); legMesh.dispose(); hornToeClaws.dispose()
    }
}

class StegoRig(
    val bodySkin: Mesh,
    val dorsalPlates: Mesh,
    val headSkin: Mesh,
    val headEyes: Mesh,
    val tailSkin: Mesh,
    val tailSpikes: Mesh,
    val legMesh: Mesh,
    val hornToeClaws: Mesh,
    val headPivot: Vec3,
    val tailPivot: Vec3
) {
    fun dispose() {
        bodySkin.dispose(); dorsalPlates.dispose(); headSkin.dispose()
        headEyes.dispose(); tailSkin.dispose(); tailSpikes.dispose()
        legMesh.dispose(); hornToeClaws.dispose()
    }
}

object DinoMeshFactory {

    fun buildTheropodRig(isTyrant: Boolean): TheropodRig {
        val prefix = if (isTyrant) "tyrant" else "raptor"
        val bodyLenScale = if (isTyrant) 1.05f else 1.0f
        val bodyDepth = if (isTyrant) 1.18f else 0.88f
        val neckLen = if (isTyrant) 0.42f else 0.46f
        val skullH = if (isTyrant) 0.21f else 0.145f
        val tailBaseLen = if (isTyrant) 0.92f else 0.82f

        return TheropodRig(
            bodySkin = Mesh.fromBakedAsset("${prefix}_body_skin"),
            bodyClaws = Mesh.fromBakedAsset("${prefix}_body_claws"),
            neckSkin = Mesh.fromBakedAsset("${prefix}_neck_skin"),
            headSkin = Mesh.fromBakedAsset("${prefix}_head_skin"),
            headTeeth = Mesh.fromBakedAsset("${prefix}_head_teeth"),
            headEyes = Mesh.fromBakedAsset("${prefix}_head_eyes"),
            jawSkin = Mesh.fromBakedAsset("${prefix}_jaw_skin"),
            jawTeeth = Mesh.fromBakedAsset("${prefix}_jaw_teeth"),
            tailBase = Mesh.fromBakedAsset("${prefix}_tail_base"),
            tailTip = Mesh.fromBakedAsset("${prefix}_tail_tip"),
            thighLeft = Mesh.fromBakedAsset("${prefix}_thigh_left"),
            thighRight = Mesh.fromBakedAsset("${prefix}_thigh_right"),
            shinFootLeft = Mesh.fromBakedAsset("${prefix}_shin_foot_left"),
            shinFootRight = Mesh.fromBakedAsset("${prefix}_shin_foot_right"),
            hipX = 0.24f * bodyDepth,
            hipY = 0.92f,
            hipZ = -0.06f * bodyLenScale,
            kneeOffsetFromHip = Vec3(0f, -0.40f, 0.16f),
            neckPivot = Vec3(0f, 1.09f, 0.58f * bodyLenScale),
            headPivotFromNeck = Vec3(0f, 0.80f * neckLen, 0.48f * neckLen),
            jawPivotFromHead = Vec3(0f, -skullH * 0.46f, 0.03f),
            tailBasePivot = Vec3(0f, 0.94f, -0.50f * bodyLenScale),
            tailTipPivotFromBase = Vec3(0f, 0.01f, -tailBaseLen + 0.03f)
        )
    }

    fun buildTrikeRig(): TrikeRig = TrikeRig(
        bodySkin = Mesh.fromBakedAsset("trike_body_skin"),
        headSkin = Mesh.fromBakedAsset("trike_head_skin"),
        headHorns = Mesh.fromBakedAsset("trike_head_horns"),
        headEyes = Mesh.fromBakedAsset("trike_head_eyes"),
        tailSkin = Mesh.fromBakedAsset("trike_tail_skin"),
        legMesh = Mesh.fromBakedAsset("trike_leg_mesh"),
        hornToeClaws = Mesh.fromBakedAsset("trike_horn_toe_claws"),
        headPivot = Vec3(0f, 0.88f, 0.84f),
        tailPivot = Vec3(0f, 0.80f, -0.74f)
    )

    fun buildStegoRig(): StegoRig = StegoRig(
        bodySkin = Mesh.fromBakedAsset("stego_body_skin"),
        dorsalPlates = Mesh.fromBakedAsset("stego_plates"),
        headSkin = Mesh.fromBakedAsset("stego_head_skin"),
        headEyes = Mesh.fromBakedAsset("stego_head_eyes"),
        tailSkin = Mesh.fromBakedAsset("stego_tail_skin"),
        tailSpikes = Mesh.fromBakedAsset("stego_tail_spikes"),
        legMesh = Mesh.fromBakedAsset("trike_leg_mesh"),
        hornToeClaws = Mesh.fromBakedAsset("trike_horn_toe_claws"),
        headPivot = Vec3(0f, 0.86f, 0.88f),
        tailPivot = Vec3(0f, 0.78f, -0.84f)
    )
}
