package com.example.game.render

class PlaneWreckMeshes(
    val fuselage: Mesh,
    val glass: Mesh,
    val orangeFin: Mesh
) {
    fun dispose() {
        fuselage.dispose(); glass.dispose(); orangeFin.dispose()
    }
}

class ShotgunMeshes(
    val metal: Mesh,
    val wood: Mesh
) {
    fun dispose() {
        metal.dispose(); wood.dispose()
    }
}

class RealisticMeshSet(
    val palmTrunk: Mesh,
    val palmCrown: Mesh,
    val pineTrunk: Mesh,
    val pineCrown: Mesh,
    val jungleFern: Mesh,
    val boulder: Mesh,
    val bunkerWall: Mesh,
    val blastGate: Mesh,
    val keypadPedestal: Mesh,
    val helipadDeck: Mesh,
    val keycard: Mesh,
    val audioLog: Mesh,
    val medInjector: Mesh,
    val meleePipe: Mesh,
    val wristWatch: Mesh,
    val woodCrate: Mesh,
    val woodPlank: Mesh,
    val fuelDrum: Mesh,
    val powerCell: Mesh,
    val powerDock: Mesh,
    val gateSwitch: Mesh,
    val pressurePlate: Mesh,
    val padlock: Mesh,
    val planeWreck: PlaneWreckMeshes,
    val planeWing: Mesh,
    val pistol: Mesh,
    val shotgun: ShotgunMeshes,
    val carbine: Mesh,
    val marcusUpperArm: Mesh,
    val marcusForearm: Mesh,
    val marcusHandOpen: Mesh,
    val marcusLeftHand: Mesh,
    val shadowQuad: Mesh
) {
    fun dispose() {
        palmTrunk.dispose(); palmCrown.dispose(); pineTrunk.dispose(); pineCrown.dispose(); jungleFern.dispose()
        boulder.dispose(); bunkerWall.dispose(); blastGate.dispose()
        keypadPedestal.dispose(); helipadDeck.dispose()
        keycard.dispose(); audioLog.dispose(); medInjector.dispose()
        meleePipe.dispose(); wristWatch.dispose()
        woodCrate.dispose(); woodPlank.dispose(); fuelDrum.dispose()
        powerCell.dispose(); powerDock.dispose(); gateSwitch.dispose()
        pressurePlate.dispose(); padlock.dispose()
        planeWreck.dispose(); planeWing.dispose()
        pistol.dispose(); shotgun.dispose(); carbine.dispose()
        marcusUpperArm.dispose(); marcusForearm.dispose(); marcusHandOpen.dispose(); marcusLeftHand.dispose()
        shadowQuad.dispose()
    }
}

object RealisticMeshFactory {
    fun buildAll(): RealisticMeshSet = RealisticMeshSet(
        palmTrunk = Mesh.fromBakedAsset("palm_trunk"),
        palmCrown = Mesh.fromBakedAsset("palm_crown"),
        pineTrunk = Mesh.fromBakedAsset("pine_trunk"),
        pineCrown = Mesh.fromBakedAsset("pine_crown"),
        jungleFern = Mesh.fromBakedAsset("jungle_fern"),
        boulder = Mesh.fromBakedAsset("boulder"),
        bunkerWall = Mesh.fromBakedAsset("bunker_wall"),
        blastGate = Mesh.fromBakedAsset("blast_gate"),
        keypadPedestal = Mesh.fromBakedAsset("keypad_pedestal"),
        helipadDeck = Mesh.fromBakedAsset("helipad_deck"),
        keycard = Mesh.fromBakedAsset("keycard"),
        audioLog = Mesh.fromBakedAsset("audio_log"),
        medInjector = Mesh.fromBakedAsset("med_injector"),
        meleePipe = Mesh.fromBakedAsset("melee_pipe"),
        wristWatch = Mesh.fromBakedAsset("wrist_watch"),
        woodCrate = Mesh.fromBakedAsset("wood_crate"),
        woodPlank = Mesh.fromBakedAsset("wood_plank"),
        fuelDrum = Mesh.fromBakedAsset("fuel_drum"),
        powerCell = Mesh.fromBakedAsset("power_cell"),
        powerDock = Mesh.fromBakedAsset("power_dock"),
        gateSwitch = Mesh.fromBakedAsset("gate_switch"),
        pressurePlate = Mesh.fromBakedAsset("pressure_plate"),
        padlock = Mesh.fromBakedAsset("padlock"),
        planeWreck = PlaneWreckMeshes(
            fuselage = Mesh.fromBakedAsset("plane_wreck_fuselage"),
            glass = Mesh.fromBakedAsset("plane_wreck_glass"),
            orangeFin = Mesh.fromBakedAsset("plane_wreck_fin")
        ),
        planeWing = Mesh.fromBakedAsset("plane_wing"),
        pistol = Mesh.fromBakedAsset("pistol"),
        shotgun = ShotgunMeshes(
            metal = Mesh.fromBakedAsset("shotgun_metal"),
            wood = Mesh.fromBakedAsset("shotgun_wood")
        ),
        carbine = Mesh.fromBakedAsset("carbine"),
        marcusUpperArm = Mesh.fromBakedAsset("marcus_upper_arm"),
        marcusForearm = Mesh.fromBakedAsset("marcus_forearm"),
        marcusHandOpen = Mesh.fromBakedAsset("marcus_hand_open"),
        marcusLeftHand = Mesh.fromBakedAsset("marcus_left_hand"),
        shadowQuad = Mesh.fromBakedAsset("shadow_quad")
    )
}
