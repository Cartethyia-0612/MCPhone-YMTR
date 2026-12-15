package dev.ymtrphone.forge;

import dev.ymtrphone.net.PhoneMessage;

/**
 * Concrete envelope registered with Forge's SimpleChannel.
 *
 * <p>Forge dispatches a received packet by the concrete runtime class of the decoded object.
 * PhoneMessage is a sealed interface, so registering that interface does not match any of its
 * record implementations. The wire format of the wrapped message is unchanged.
 */
record ForgePhonePacket(PhoneMessage message) {}
