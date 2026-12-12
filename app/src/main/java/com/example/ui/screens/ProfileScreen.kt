package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AdminAccessContext
import com.example.data.UserPrivate
import com.example.data.ZikuCatalog
import com.example.data.countryFlagFor
import com.example.data.formatIndianCoins
import com.example.ui.components.FramedAvatar
import com.example.ui.components.VipSvipBadgePill
import com.example.ui.screens.admin.AdminRoleBadgePill
import com.example.ui.theme.ZikuAmber
import com.example.ui.theme.ZikuCyan
import com.example.ui.theme.ZikuGold
import com.example.ui.theme.ZikuMagenta
import com.example.ui.theme.ZikuMidnight
import com.example.ui.theme.ZikuObsidian

enum class ProfileDestination {
    HUB,
    WALLET,
    VIP,
    SVIP,
    LEVEL,
    MEDAL,
    CP_SPACE,
    FAMILY,
    BAG,
    DRESS_STORE,
    INVITE,
    SECURITY,
    SUPPORT,
    ADMIN_PANEL
}

@Composable
fun ProfileScreen(
    user: UserPrivate,
    adminAccessContext: AdminAccessContext = AdminAccessContext(),
    onNavigate: (ProfileDestination) -> Unit,
    onCopiedToast: (String) -> Unit,
    onRedeemCdKey: (String) -> Unit,
    onUpdateProfile: (displayName: String, country: String, photoUrl: String, gender: String) -> Unit
) {
    val context = LocalContext.current
    var showCdKeyDialog by remember { mutableStateOf(false) }
    var showEditProfileSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF3F6FB))
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Light Pastel Hero Profile Header (Screenshot 160748)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFD5E9FA), Color(0xFFE7EFFA), Color(0xFFF3F6FB))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Subtle ZIKU PARTY official branding bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = Color(0xFF0A336E),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.2.dp, ZikuGold),
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("profile_brand_logo")
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ziku_party_official_logo),
                                    contentDescription = "Official ZIKU PARTY Logo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ZIKU PARTY",
                                color = Color(0xFF0F2C59),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        }
                        VipSvipBadgePill(vipLevel = user.vipLevel, svipLevel = user.svipLevel)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Avatar + Name + Gender + Country + ID Copy + Edit Profile Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showEditProfileSheet = true }
                                .testTag("profile_avatar_edit_trigger")
                        ) {
                            FramedAvatar(
                                photoUrl = user.photoUrl,
                                displayName = user.displayName,
                                equippedFrame = if (user.equippedFrame != "NONE") user.equippedFrame else "VIP_1",
                                size = 76.dp,
                                animateFrame = true
                            )
                            Surface(
                                color = ZikuGold,
                                shape = CircleShape,
                                border = BorderStroke(1.5.dp, Color.White),
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Change DP",
                                        tint = Color(0xFF3E2723),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = user.displayName,
                                    color = Color(0xFF1E293B),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .testTag("profile_display_name")
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = if (user.gender == "FEMALE") Color(0xFFEC4899) else Color(0xFF38BDF8),
                                    shape = CircleShape,
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = when (user.gender) {
                                                "FEMALE" -> "♀"
                                                "OTHER" -> "✦"
                                                else -> "♂"
                                            },
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(5.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Ziku ID", user.zikuId))
                                            onCopiedToast("Copied Ziku ID: ${user.zikuId}")
                                        }
                                        .padding(vertical = 2.dp)
                                        .testTag("profile_id_badge")
                                ) {
                                    Text(
                                        text = "ID:${user.zikuId}",
                                        color = Color(0xFF64748B),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy ID",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }

                                Surface(
                                    color = Color(0xFFE2E8F0),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("profile_country_badge")
                                ) {
                                    Text(
                                        text = "${countryFlagFor(user.country)} ${user.country.ifBlank { "India" }}",
                                        color = Color(0xFF1E293B),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            AdminRoleBadgePill(
                                role = adminAccessContext.role,
                                isPrimarySuperAdmin = adminAccessContext.isPrimarySuperAdmin,
                                modifier = Modifier.testTag("profile_role_badge")
                            )
                        }

                        Surface(
                            color = Color(0xFF0F2C59),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ZikuGold),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showEditProfileSheet = true }
                                .testTag("profile_edit_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Profile",
                                    tint = ZikuGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Edit",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Following / Followers / Visitors row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SocialStatColumn(value = user.followingCount, label = "Following")
                        SocialStatColumn(value = user.followersCount, label = "Followers")
                        SocialStatColumn(value = user.visitorsCount, label = "Visitors")
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Crimson SVIP Shield Banner (Screenshot 160748)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF5A0A0C), Color(0xFF7B1113), Color(0xFF360508))
                                )
                            )
                            .border(1.dp, ZikuGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .clickable { onNavigate(ProfileDestination.SVIP) }
                            .testTag("profile_svip_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("👑", fontSize = 16.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (user.svipLevel > 0) "SVIP ${user.svipLevel}" else "SVIP",
                                        color = Color(0xFFF6D28B),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 18.sp,
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.clickable { onNavigate(ProfileDestination.VIP) }
                                    ) {
                                        Text(
                                            text = "VIP ${user.vipLevel}/9",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Unlock SVIP, enjoy premium privileges",
                                    color = Color(0xFFEBD9C8),
                                    fontSize = 12.sp
                                )
                            }

                            // Metallic SVIP Shield Emblem
                            Surface(
                                color = Color(0xFF1D4ED8),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(2.dp, Color(0xFFE0F2FE)),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF93C5FD), Color(0xFF1E3A8A), Color(0xFF60A5FA))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = "SVIP Shield",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "SVIP",
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Authorized Staff Admin Panel Card (Strictly hidden from Normal Users & suspended staff)
        if (adminAccessContext.canAccessAdminPanel) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, ZikuGold),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF312E81))
                            )
                        )
                        .clickable { onNavigate(ProfileDestination.ADMIN_PANEL) }
                        .testTag("profile_admin_panel_entry")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ZikuGold.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Admin Panel",
                                    tint = ZikuGold,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Admin Panel",
                                    color = ZikuGold,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "${adminAccessContext.role.displayTitle} • Tap to open management console",
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Admin Panel",
                            tint = ZikuGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Main Clean White Action List Card matching Screenshot 160748 order
        item {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfileLightMenuRow(
                        icon = Icons.Default.AccountBalanceWallet,
                        iconTint = Color(0xFF0284C7),
                        iconBg = Color(0xFFE0F2FE),
                        title = "Wallet",
                        trailingText = "${formatIndianCoins(user.coins)} 🪙",
                        testTag = "profile_menu_wallet",
                        onClick = { onNavigate(ProfileDestination.WALLET) }
                    )
                    MenuRowDivider()
                    ProfileLightMenuRow(
                        icon = Icons.Default.PersonAdd,
                        iconTint = Color(0xFFB45309),
                        iconBg = Color(0xFFFEF3C7),
                        title = "Invite",
                        badgePillText = "🪙 Free",
                        badgePillBg = Color(0xFF1E40AF),
                        testTag = "profile_menu_invite",
                        onClick = { onNavigate(ProfileDestination.INVITE) }
                    )
                    MenuRowDivider()
                    ProfileLightMenuRow(
                        icon = Icons.Default.EmojiEvents,
                        iconTint = Color(0xFFD97706),
                        iconBg = Color(0xFFFEF3C7),
                        title = "Level",
                        trailingText = "Lv.${user.userLevel}",
                        testTag = "profile_menu_level",
                        onClick = { onNavigate(ProfileDestination.LEVEL) }
                    )
                    MenuRowDivider()
                    ProfileLightMenuRow(
                        icon = Icons.Default.MilitaryTech,
                        iconTint = Color(0xFFEA580C),
                        iconBg = Color(0xFFFFEDD5),
                        title = "Medal",
                        trailingText = if (user.showcaseMedals.isNotEmpty()) "${user.showcaseMedals.size} Equipped" else "${user.ownedMedals.size} Owned",
                        testTag = "profile_menu_medal",
                        onClick = { onNavigate(ProfileDestination.MEDAL) }
                    )
                    MenuRowDivider()
                    ProfileLightMenuRow(
                        icon = Icons.Default.Favorite,
                        iconTint = Color(0xFFEC4899),
                        iconBg = Color(0xFFFCE7F3),
                        title = "CP Space",
                        trailingText = user.cpPartnerName.ifBlank { "Single" },
                        testTag = "profile_menu_cp_space",
                        onClick = { onNavigate(ProfileDestination.CP_SPACE) }
                    )
                    MenuRowDivider()
                    ProfileLightMenuRow(
                        icon = Icons.Default.Groups,
                        iconTint = Color(0xFF2563EB),
                        iconBg = Color(0xFFDBEAFE),
                        title = "Family",
                        trailingText = user.familyName.ifBlank { "Join / Create" },
                        testTag = "profile_menu_family",
                        onClick = { onNavigate(ProfileDestination.FAMILY) }
                    )
                    MenuRowDivider()
                    val bagCount = user.ownedVehicles.size + user.ownedFrames.size + user.ownedThemes.size
                    ProfileLightMenuRow(
                        icon = Icons.Default.Backpack,
                        iconTint = Color(0xFF0891B2),
                        iconBg = Color(0xFFCFFAFE),
                        title = "Bag",
                        trailingText = if (bagCount > 0) "$bagCount Items" else "Empty",
                        testTag = "profile_menu_bag",
                        onClick = { onNavigate(ProfileDestination.BAG) }
                    )
                    MenuRowDivider()
                    ProfileLightMenuRow(
                        icon = Icons.Default.Checkroom,
                        iconTint = Color(0xFFE11D48),
                        iconBg = Color(0xFFFFE4E6),
                        title = "Dress",
                        trailingText = "Store",
                        testTag = "profile_menu_dress",
                        onClick = { onNavigate(ProfileDestination.DRESS_STORE) }
                    )
                    MenuRowDivider()
                    ProfileLightMenuRow(
                        icon = Icons.Default.ConfirmationNumber,
                        iconTint = Color(0xFFDB2777),
                        iconBg = Color(0xFFFCE7F3),
                        title = "CD-KEY",
                        trailingText = "${user.redeemedCdKeys.size} Used",
                        testTag = "profile_menu_cdkey",
                        onClick = { showCdKeyDialog = true }
                    )
                }
            }
        }

        // Secondary Security, VIP 1-9 & Support Card
        item {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfileLightMenuRow(
                        icon = Icons.Default.Shield,
                        iconTint = Color(0xFF7C3AED),
                        iconBg = Color(0xFFEDE9FE),
                        title = "VIP (1 to 9)",
                        trailingText = if (user.vipLevel > 0) "VIP ${user.vipLevel}" else "Unlock",
                        testTag = "profile_menu_vip",
                        onClick = { onNavigate(ProfileDestination.VIP) }
                    )
                    MenuRowDivider()
                    ProfileLightMenuRow(
                        icon = Icons.Default.Security,
                        iconTint = Color(0xFF059669),
                        iconBg = Color(0xFFD1FAE5),
                        title = "Security System",
                        trailingText = "Protected",
                        testTag = "profile_menu_security",
                        onClick = { onNavigate(ProfileDestination.SECURITY) }
                    )
                    MenuRowDivider()
                    ProfileLightMenuRow(
                        icon = Icons.Default.SupportAgent,
                        iconTint = Color(0xFF0284C7),
                        iconBg = Color(0xFFE0F2FE),
                        title = "Support & Customer Care",
                        trailingText = "24/7 Help",
                        testTag = "profile_menu_support",
                        onClick = { onNavigate(ProfileDestination.SUPPORT) }
                    )
                }
            }
        }
    }

    if (showCdKeyDialog) {
        CdKeyRedeemDialog(
            redeemed = user.redeemedCdKeys,
            onDismiss = { showCdKeyDialog = false },
            onRedeem = { code ->
                showCdKeyDialog = false
                onRedeemCdKey(code)
            }
        )
    }

    if (showEditProfileSheet) {
        EditProfileBottomSheet(
            user = user,
            onDismiss = { showEditProfileSheet = false },
            onSave = { name, country, photo, gender ->
                showEditProfileSheet = false
                onUpdateProfile(name, country, photo, gender)
            }
        )
    }
}

@Composable
private fun SocialStatColumn(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            color = Color(0xFF1E293B),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 18.sp
        )
        Text(
            text = label,
            color = Color(0xFF64748B),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun MenuRowDivider() {
    HorizontalDivider(
        color = Color(0xFFF1F5F9),
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun ProfileLightMenuRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    trailingText: String? = null,
    badgePillText: String? = null,
    badgePillBg: Color = Color(0xFF1E40AF),
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            color = Color(0xFF1E293B),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (badgePillText != null) {
            Surface(
                color = badgePillBg,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, ZikuGold)
            ) {
                Text(
                    text = badgePillText,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        } else if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                color = Color(0xFF64748B),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color(0xFF94A3B8),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun CdKeyRedeemDialog(
    redeemed: List<String>,
    onDismiss: () -> Unit,
    onRedeem: (String) -> Unit
) {
    var codeInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZikuMidnight,
        title = { Text("Redeem CD-KEY", color = ZikuGold, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter an official ZIKU PARTY gift key to claim instant bonus coins:",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { if (it.length <= 20) codeInput = it.uppercase() },
                    label = { Text("Enter CD-KEY (e.g. ZIKU2026)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cdkey_input")
                )
                Text("Official Gift Keys (Tap to fill):", color = ZikuCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ZikuCatalog.validCdKeys.keys.take(3).forEach { key ->
                        val alreadyUsed = redeemed.contains(key)
                        Surface(
                            color = if (alreadyUsed) Color.White.copy(alpha = 0.08f) else ZikuMagenta.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (alreadyUsed) Color.Gray else ZikuGold),
                            modifier = Modifier.clickable(enabled = !alreadyUsed) { codeInput = key }
                        ) {
                            Text(
                                text = if (alreadyUsed) "$key ✓" else key,
                                color = if (alreadyUsed) Color.Gray else ZikuGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onRedeem(codeInput) },
                enabled = codeInput.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = ZikuGold, contentColor = ZikuObsidian),
                modifier = Modifier.testTag("cdkey_redeem_button")
            ) {
                Text("Redeem Now", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Color.White) }
        }
    )
}
