# Hardware Research Workflow (Android-Only)

This document defines the physical-hardware investigation workflow for the project. It is a research/development track, not a feature request for the shipped HomeHost game app. Board-inspection utilities, USB permissions, diagnostic services and any remote workstation integration must remain separate from the Standard and Mochi Cuteness Lab app flavours unless a later, separately reviewed decision changes that boundary.

## 1. Non-negotiable workstation constraints

The Android tablet is the only local computer available for this work.

### Confirmed working equipment

- Android tablet (primary workstation).
- Multimeter.
- USB data cable.
- The target board and a way to power it safely.
- Android applications can be installed and custom Android applications can be developed/tested on the tablet.

### Do not assume

No laptop or desktop PC, soldering station, oscilloscope, logic analyser, bench power supply, USB-UART adapter, USB programmer, external debug probe or other interface hardware is available. Do not design a step that requires one of these unless the user later confirms that the item is available.

The exact multimeter model, tablet USB-host/OTG support, board model, board port functions and available board-side components must be confirmed when they become relevant. Never infer them from the shape of a connector or from a chip marking alone.

## 2. Preferred computing architecture

Use the least complicated environment that can complete the task:

1. **Native Android first.** Use Android apps and APIs for USB permissions, device enumeration, descriptor inspection, data capture and evidence logging.
2. **Termux on the tablet.** Use it for shell utilities, Git, scripts, text processing, parsers and other command-line tasks that work in Android's environment.
3. **Linux userland on the tablet when needed.** A proot-based distribution can provide Linux command-line tools and a familiar filesystem. It is not a separate PC, does not provide a new kernel, and does not automatically grant raw USB, kernel-module, privileged networking or hardware access.
4. **Cloud CI before a cloud desktop.** Prefer repository-hosted CI (for example, GitHub Actions) for reproducible builds, tests and jobs that need a conventional Linux runner. Retrieve generated artifacts back onto the tablet.
5. **Cloud workstation only when justified.** Use an ephemeral or otherwise controlled cloud machine for software that genuinely needs a desktop Linux/Windows environment or resources unavailable on the tablet. Keep source and outputs in versioned repository branches or build artifacts.
6. **USB-to-cloud relay only as a later, explicit design.** The board remains physically connected to the tablet. A tablet-side Android utility must first acquire the device and capture the required information. Only the specific captured data or a narrowly scoped, authenticated stream may be relayed to cloud tooling. Do not assume a cloud VM can directly see a USB device plugged into the tablet.

A PC emulator or proot environment is an optional compatibility layer, not a promise that desktop-only hardware tools will work. Validate each tool against the required kernel features, drivers, architecture and hardware access before depending on it.

## 3. Android USB investigation

When the board exposes a USB device interface and the tablet supports USB host mode, prefer a small, purpose-built Android utility using the Android USB Host APIs.

The initial utility should be read-oriented and should:

- Request USB host permission through Android's normal device permission flow.
- Enumerate attached devices and record vendor ID, product ID, device version, class/subclass/protocol, configurations, interfaces, alternate settings and endpoints where exposed.
- Record endpoint direction, transfer type, maximum packet size and interface associations.
- Display manufacturer, product and serial strings only when the device exposes them and Android grants access.
- Allow an operator to select an interface and perform only protocol-appropriate, bounded reads after the interface is identified.
- Save timestamped logs and raw captures locally, with an export path suitable for copying to the repository or a cloud job.
- Keep a visible session log of permissions granted, interface claims, requests made, errors and disconnects.
- Default to no writes, no firmware updates, no bootloader commands and no undocumented control transfers.

Do not confuse a USB connector with a USB data interface. A connector may be power-only, host-only, disabled in firmware or wired for a different purpose. USB enumeration can reveal only what the board's firmware and hardware expose; it cannot directly inspect arbitrary PCB traces or internal chip buses.

Do not assume Termux or a proot Linux environment can directly open the board's USB device node. On Android, use an Android app/API as the hardware-facing layer unless the device, OS build and permissions have been verified to support another route.

## 4. Physical inspection and multimeter procedure

Use a staged, evidence-first process:

1. Photograph both sides of the board before moving cables or disturbing labels. Capture full-board context and readable close-ups of each marking.
2. Record the board model/revision, connector labels, visible damage, component markings and the exact power source used.
3. Identify the intended power input from reliable board markings or documentation before applying power. Do not guess voltage or polarity.
4. With power removed, use continuity/resistance mode only for appropriate unpowered checks. Never use resistance or continuity mode on an energised circuit.
5. Use voltage mode for powered measurements, with the probes secured and the expected reference point understood. Record the meter range, polarity, probe points and whether the board was powered.
6. Before connecting the tablet, verify the board's USB port function and electrical arrangement. Do not connect an unknown or externally driven signal to the tablet's USB data or power pins.
7. Avoid back-powering the board through USB, feeding power from the tablet into an unknown rail, shorting adjacent pins, or probing fine-pitch contacts in a way that can bridge them.
8. Stop if the board becomes hot unexpectedly, smells, smokes, behaves erratically or presents an uncertain power/ground arrangement.

Never perform continuity/resistance measurements on a powered board. Never apply voltage to an unidentified test pad. Do not improvise a UART connection using only a data cable: UART-level pins and USB data pins are different electrical interfaces and require a verified compatible interface.

## 5. Evidence and result quality

Every observation must be labelled as one of:

- **Confirmed:** directly observed or measured, with the conditions recorded.
- **Strong inference:** supported by markings, datasheets or multiple independent observations, but not directly verified.
- **Hypothesis:** a plausible explanation requiring a test.
- **Unknown:** not yet established.

For each experiment, record:

- Experiment ID and date/time.
- Question being tested and why it matters.
- Board model/revision and power state.
- Exact equipment and cable used.
- Photos, chip markings, USB descriptors or measurements.
- Measurement units, meter mode/range, probe points and conditions.
- Commands or app version used, plus raw logs where possible.
- Result, interpretation, confidence and next safe test.
- Any security setting or permission temporarily changed, and confirmation it was restored.

Preserve original photos and raw captures. Do not replace raw evidence with edited images or summaries. Avoid publishing device serial numbers, network credentials, tokens, private keys or other secrets in a public repository; redact them in a derivative copy while preserving the original locally where safe.

## 6. Security and permissions

Use Android's ordinary permission model and explicit USB-device permission prompts whenever possible. Do not root or unlock the tablet merely because a tool suggests it; first establish the exact missing capability and whether a safer API or cloud-side alternative exists.

If a temporary security change is genuinely necessary:

1. Identify the exact setting and the specific blocker it resolves.
2. Prefer a per-app, temporary or narrowly scoped change over a device-wide reduction.
3. Record the original value before changing it.
4. Keep the tablet offline from untrusted networks during the sensitive operation when practical.
5. Perform only the authorised task.
6. Restore the original setting immediately afterward and verify the restored state.
7. Record the change and restoration in the experiment log.

Do not disable protections wholesale, expose ADB or diagnostic services to public networks, share unauthenticated relay endpoints, or leave persistent privileged access enabled. User approval for a particular temporary operation is not blanket approval for unrelated security changes.

For cloud relays, use short-lived credentials, authenticated and encrypted transport, narrowly scoped endpoints and explicit start/stop controls. Do not send secrets, full device backups or unrelated tablet data to the cloud. Do not rely on the repository's staged Remote Access Foundation as a deployed production service; its current status is documented separately in the main README.

## 7. Cloud and build workflow

- Keep the source of truth in GitHub.
- Make changes on a dedicated research branch when they affect board tooling or experimental scripts.
- Use GitHub Actions for repeatable builds, unit tests, static checks and artifact production where possible.
- Download build artifacts and test reports to the Android tablet for inspection.
- Keep cloud machines disposable where possible; do not store board credentials or long-lived tablet credentials in their images.
- If a tool requires interactive GUI access, use a controlled remote desktop session from the tablet rather than assuming a local PC exists.
- If an experiment requires live board interaction, capture data at the tablet first. A cloud runner can analyse the capture; live hardware control through a relay requires its own explicit design and safety review.

## 8. Investigation sequence

Work one question and one physical experiment at a time:

1. **Inventory:** identify the exact board, revision, visible connectors and available components/tools.
2. **Visual inspection:** photograph the board and transcribe every readable marking.
3. **Documentation research:** locate manufacturer documentation and credible datasheets for identified components.
4. **Safe electrical baseline:** establish known power input, ground reference and non-invasive voltage/continuity observations.
5. **USB capability check:** verify tablet host support and determine whether the board exposes a data-capable USB device interface.
6. **Read-only enumeration:** collect USB descriptors and identify exposed interfaces.
7. **Protocol research:** inspect only documented or safely identified interfaces; capture bounded, read-only exchanges.
8. **Targeted follow-up:** select the next test based on evidence, not guesswork.
9. **Firmware or write operations:** treat these as a separate high-risk phase requiring an identified target, a verified recovery path, a backup where feasible and explicit approval for that specific operation.

A result that cannot be obtained with the available equipment must be reported as a limitation, not silently converted into an assumed finding.

## 9. Acceptance criteria for this workflow

A hardware-research task is ready to proceed only when:

- The required equipment is confirmed to be available.
- The board's power and connection arrangement is understood well enough for the proposed test.
- The task can be performed using the tablet, multimeter, USB data cable and confirmed board facilities, or a clearly identified cloud-side software step.
- The proposed action is reversible or its risks and recovery plan are explicitly documented.
- The evidence to collect and the expected interpretation are stated before the experiment begins.

The default outcome of this workflow is a safe, read-only observation. Destructive writes, firmware changes, invasive probing and broad security reductions are never implied by the general project authorisation.
