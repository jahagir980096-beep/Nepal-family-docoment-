package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.PureWhite

private val GoldAccent = Color(0xFFD4A017)
private val GoldSoft = Color(0xFFFDE68A)
private val NavyAccent = Color(0xFF1E3A8A)
private val BlueAccent = Color(0xFF1565C0)
private val TealAccent = Color(0xFF0F766E)
private val GreenAccent = Color(0xFF1B8754)
private val CreamPaper = Color(0xFFFFFCF3)
private val RosePaper = Color(0xFFFFF5F6)
private val SkyTint = Color(0xFFE3F2FD)

/**
 * Miniature Nagarik-style document card/passport/certificate artwork logos
 * for each Nepali Family Docs category. Crisp at any resolution with zero APK bloat.
 */
@Composable
fun DocumentCategoryArtwork(
    categoryKey: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (categoryKey) {
            "citizenship" -> CitizenshipCardLogo()
            "national_id" -> NationalIdCardLogo()
            "passport" -> PassportBookLogo()
            "birth_cert" -> CertificateLogo(
                accent = Color(0xFFE65100),
                paper = CreamPaper,
                sealColor = GoldAccent,
                centerIcon = { Icon(Icons.Outlined.ChildCare, null, tint = Color(0xFFE65100), modifier = Modifier.size(11.dp)) }
            )
            "marriage_cert" -> CertificateLogo(
                accent = CrimsonPrimary,
                paper = RosePaper,
                sealColor = CrimsonBright,
                centerIcon = { Icon(Icons.Outlined.Favorite, null, tint = CrimsonBright, modifier = Modifier.size(10.dp)) }
            )
            "driving_license" -> DrivingLicenseLogo()
            "pan_card" -> PanCardLogo()
            "voter_id" -> VoterIdLogo()
            "visa" -> VisaStickerLogo()
            "work_permit" -> PermitCardLogo(
                badge = "WORK",
                accent = BlueAccent,
                tint = Color(0xFFEAF3FF),
                icon = { Icon(Icons.Outlined.WorkOutline, null, tint = BlueAccent, modifier = Modifier.size(12.dp)) }
            )
            "residence_permit" -> PermitCardLogo(
                badge = "RES",
                accent = GreenAccent,
                tint = Color(0xFFEAF7EF),
                icon = { Icon(Icons.Outlined.Home, null, tint = GreenAccent, modifier = Modifier.size(12.dp)) }
            )
            "educational" -> AcademicCertLogo()
            "marksheet" -> MarkSheetLogo()
            "medical" -> MedicalCardLogo()
            "insurance" -> InsuranceCardLogo()
            "lalpurja" -> LalpurjaMapLogo()
            "bank" -> BankCardLogo()
            "add_new" -> AddCustomLogo()
            else -> GenericFolderLogo(isCustom = categoryKey.startsWith("custom_"))
        }
    }
}

@Composable
private fun CitizenshipCardLogo() {
    Surface(
        modifier = Modifier.width(50.dp).height(34.dp),
        shape = RoundedCornerShape(5.dp),
        color = CreamPaper,
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, CrimsonPrimary.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(CrimsonPrimary)
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(4.dp).clip(CircleShape).background(GoldSoft))
                    Text("ने.ना.", color = PureWhite, fontSize = 5.sp, fontWeight = FontWeight.Bold)
                    NepalMiniFlag(modifier = Modifier.size(width = 5.dp, height = 6.dp))
                }
            }
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MiniLine(CrimsonPrimary.copy(alpha = 0.65f), 0.72f)
                    MiniLine(Color(0xFF6B5B5B), 0.95f)
                    MiniLine(Color(0xFF8C7A7A), 0.80f)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(CrimsonBright.copy(alpha = 0.75f)))
                        MiniLine(Color(0xFFB5A4A4), 0.6f)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(width = 12.dp, height = 16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFEADEDE))
                        .border(0.6.dp, CrimsonPrimary.copy(alpha = 0.35f), RoundedCornerShape(2.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Person, null, tint = CrimsonPrimary, modifier = Modifier.size(10.dp))
                }
            }
        }
    }
}

@Composable
private fun NationalIdCardLogo() {
    Surface(
        modifier = Modifier.width(50.dp).height(34.dp),
        shape = RoundedCornerShape(5.dp),
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, CrimsonPrimary.copy(alpha = 0.45f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(PureWhite, Color(0xFFFFEBEE))))
        ) {
            // Top subtle red accent bar
            Box(Modifier.fillMaxWidth().height(5.dp).background(Brush.horizontalGradient(listOf(CrimsonDeep, CrimsonBright))))
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 4.dp, end = 4.dp, top = 7.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    // Gold smart chip
                    Box(
                        modifier = Modifier
                            .size(width = 10.dp, height = 8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFF5D061), GoldAccent)))
                            .border(0.5.dp, Color(0xFF9C6F00), RoundedCornerShape(2.dp))
                    )
                    Text("NID", fontSize = 5.sp, fontWeight = FontWeight.ExtraBold, color = CrimsonPrimary)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MiniLine(CrimsonPrimary, 0.78f)
                    MiniLine(Color(0xFF5D4D4D), 0.96f)
                    MiniLine(Color(0xFF8C7A7A), 0.65f)
                }
                Box(
                    modifier = Modifier
                        .size(width = 11.dp, height = 15.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFF3E2E2)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Person, null, tint = CrimsonDeep, modifier = Modifier.size(9.dp))
                }
            }
        }
    }
}

@Composable
private fun PassportBookLogo() {
    Surface(
        modifier = Modifier.width(34.dp).height(46.dp),
        shape = RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 6.dp, bottomEnd = 6.dp),
        color = CrimsonDeep,
        shadowElevation = 3.dp,
        border = BorderStroke(0.8.dp, GoldAccent.copy(alpha = 0.55f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(CrimsonPrimary, CrimsonDeep)))
        ) {
            // Spine crease line
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.22f))
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(start = 4.dp, end = 2.dp, top = 5.dp, bottom = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("NEPAL", color = GoldSoft, fontSize = 5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .border(1.dp, GoldSoft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Public, null, tint = GoldSoft, modifier = Modifier.size(11.dp))
                }
                // Biometric e-Passport icon strip
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(5.dp)
                        .border(0.7.dp, GoldSoft, RoundedCornerShape(1.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(3.dp).clip(CircleShape).background(GoldSoft))
                }
            }
        }
    }
}

@Composable
private fun DrivingLicenseLogo() {
    Surface(
        modifier = Modifier.width(50.dp).height(34.dp),
        shape = RoundedCornerShape(5.dp),
        color = SkyTint,
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, BlueAccent.copy(alpha = 0.5f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(PureWhite, Color(0xFFD9ECFF))))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(7.dp).background(BlueAccent).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("LICENSE", color = PureWhite, fontSize = 4.5.sp, fontWeight = FontWeight.Bold)
                NepalMiniFlag(modifier = Modifier.size(width = 4.5.dp, height = 5.5.dp))
            }
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 4.dp, end = 4.dp, top = 9.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 10.dp, height = 8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFF5D061), GoldAccent)))
                        .border(0.5.dp, Color(0xFF9C6F00), RoundedCornerShape(2.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MiniLine(BlueAccent, 0.85f)
                    MiniLine(Color(0xFF475569), 0.72f)
                    MiniLine(Color(0xFF64748B), 0.90f)
                }
                Box(
                    modifier = Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(BlueAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.DirectionsCar, null, tint = BlueAccent, modifier = Modifier.size(10.dp))
                }
            }
        }
    }
}

@Composable
private fun PanCardLogo() {
    Surface(
        modifier = Modifier.width(50.dp).height(34.dp),
        shape = RoundedCornerShape(5.dp),
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, TealAccent.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(Brush.horizontalGradient(listOf(TealAccent, Color(0xFF0D9488))))
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PAN", color = PureWhite, fontSize = 6.5.sp, fontWeight = FontWeight.ExtraBold)
                    Box(Modifier.size(width = 10.dp, height = 3.dp).clip(RoundedCornerShape(1.dp)).background(GoldSoft))
                }
            }
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 5.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(10.dp).clip(CircleShape).background(CrimsonPrimary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(CrimsonPrimary))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                        MiniLine(TealAccent, 0.85f)
                        MiniLine(Color(0xFF64748B), 0.65f)
                    }
                }
                // Mini barcode stripe
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    listOf(2.dp, 1.dp, 3.dp, 1.dp, 2.dp, 1.dp, 1.dp, 3.dp, 1.dp, 2.dp, 1.dp, 2.dp).forEach { w ->
                        Box(Modifier.width(w).height(4.dp).background(Color(0xFF1F2937)))
                    }
                }
            }
        }
    }
}

@Composable
private fun VoterIdLogo() {
    Surface(
        modifier = Modifier.width(50.dp).height(34.dp),
        shape = RoundedCornerShape(5.dp),
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, NavyAccent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(CrimsonPrimary))
                Box(Modifier.weight(1f).fillMaxHeight().background(NavyAccent))
            }
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier.size(width = 11.dp, height = 14.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFE2E8F0)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Person, null, tint = NavyAccent, modifier = Modifier.size(9.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MiniLine(NavyAccent, 0.8f)
                    MiniLine(Color(0xFF64748B), 0.9f)
                    Box(
                        modifier = Modifier.size(9.dp).clip(CircleShape).background(CrimsonPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Check, null, tint = PureWhite, modifier = Modifier.size(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun VisaStickerLogo() {
    Surface(
        modifier = Modifier.width(48.dp).height(36.dp),
        shape = RoundedCornerShape(5.dp),
        color = Color(0xFFF3FBFA),
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, TealAccent.copy(alpha = 0.5f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(9.dp).background(TealAccent).padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text("VISA", color = PureWhite, fontSize = 6.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
            }
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 4.dp, end = 4.dp, top = 11.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Outlined.Public, null, tint = TealAccent, modifier = Modifier.size(15.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                    MiniLine(Color(0xFF334155), 0.88f)
                    MiniLine(Color(0xFF64748B), 0.65f)
                    MiniLine(Color(0xFF94A3B8), 0.80f)
                }
            }
            // Angled crimson entry stamp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 3.dp, bottom = 2.dp)
                    .rotate(-14f)
                    .border(0.8.dp, CrimsonPrimary, CircleShape)
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            ) {
                Text("OK", color = CrimsonPrimary, fontSize = 4.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PermitCardLogo(
    badge: String,
    accent: Color,
    tint: Color,
    icon: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.width(50.dp).height(34.dp),
        shape = RoundedCornerShape(5.dp),
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(8.dp).background(accent).padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(badge, color = PureWhite, fontSize = 5.sp, fontWeight = FontWeight.ExtraBold)
            }
            Row(
                modifier = Modifier.fillMaxSize().background(tint.copy(alpha = 0.45f)).padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier.size(16.dp).clip(CircleShape).background(tint).border(0.7.dp, accent.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) { icon() }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MiniLine(accent, 0.85f)
                    MiniLine(Color(0xFF64748B), 0.72f)
                    MiniLine(Color(0xFF94A3B8), 0.90f)
                }
            }
        }
    }
}

@Composable
private fun CertificateLogo(
    accent: Color,
    paper: Color,
    sealColor: Color,
    centerIcon: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.width(38.dp).height(46.dp),
        shape = RoundedCornerShape(4.dp),
        color = paper,
        shadowElevation = 2.dp,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .border(0.5.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(2.dp))
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(Modifier.fillMaxWidth(0.75f).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(accent))
            centerIcon()
            Column(verticalArrangement = Arrangement.spacedBy(2.5.dp), modifier = Modifier.fillMaxWidth()) {
                MiniLine(Color(0xFF6B5B5B), 1f)
                MiniLine(Color(0xFF9CA3AF), 0.75f)
            }
            Box(
                modifier = Modifier.size(10.dp).clip(CircleShape).background(sealColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Star, null, tint = PureWhite, modifier = Modifier.size(6.dp))
            }
        }
    }
}

@Composable
private fun AcademicCertLogo() {
    Surface(
        modifier = Modifier.width(40.dp).height(46.dp),
        shape = RoundedCornerShape(4.dp),
        color = CreamPaper,
        shadowElevation = 2.dp,
        border = BorderStroke(1.1.dp, Color(0xFF4527A0).copy(alpha = 0.6f))
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.5.dp)
            ) {
                Box(Modifier.fillMaxWidth(0.8f).height(3.5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF4527A0)))
                MiniLine(Color(0xFF6B5B5B), 0.9f)
                MiniLine(Color(0xFF94A3B8), 0.75f)
                MiniLine(Color(0xFF94A3B8), 0.85f)
            }
            // Gold seal + crimson ribbon
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(12.dp).clip(CircleShape).background(GoldAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Verified, null, tint = PureWhite, modifier = Modifier.size(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.offset(y = (-2).dp)) {
                    Box(Modifier.width(2.5.dp).height(5.dp).background(CrimsonPrimary))
                    Box(Modifier.width(2.5.dp).height(5.dp).background(CrimsonPrimary))
                }
            }
        }
    }
}

@Composable
private fun MarkSheetLogo() {
    Surface(
        modifier = Modifier.width(38.dp).height(46.dp),
        shape = RoundedCornerShape(4.dp),
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, Color(0xFF4527A0).copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(7.dp).background(Color(0xFF4527A0)))
            Column(
                modifier = Modifier.fillMaxSize().padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                repeat(4) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.weight(1.3f).height(2.5.dp).background(Color(0xFFCBD5E1)))
                        Box(Modifier.weight(0.6f).height(2.5.dp).background(Color(0xFF94A3B8)))
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "A+",
                    color = GreenAccent,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun MedicalCardLogo() {
    Surface(
        modifier = Modifier.width(48.dp).height(36.dp),
        shape = RoundedCornerShape(6.dp),
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, CrimsonPrimary.copy(alpha = 0.4f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Bold red cross center-left
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFFFFEBEE)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.MedicalServices, null, tint = CrimsonBright, modifier = Modifier.size(14.dp))
            }
            // ECG pulse line
            Canvas(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 5.dp)
                    .width(17.dp)
                    .height(16.dp)
            ) {
                val p = Path().apply {
                    moveTo(0f, size.height * 0.55f)
                    lineTo(size.width * 0.25f, size.height * 0.55f)
                    lineTo(size.width * 0.42f, size.height * 0.15f)
                    lineTo(size.width * 0.6f, size.height * 0.85f)
                    lineTo(size.width * 0.78f, size.height * 0.45f)
                    lineTo(size.width, size.height * 0.55f)
                }
                drawPath(p, color = CrimsonPrimary, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
            }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp).background(CrimsonBright))
        }
    }
}

@Composable
private fun InsuranceCardLogo() {
    Surface(
        modifier = Modifier.width(46.dp).height(38.dp),
        shape = RoundedCornerShape(6.dp),
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(0.9.dp, Color(0xFFC2185B).copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(PureWhite, Color(0xFFFCE4EC)))).padding(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.size(18.dp).clip(CircleShape).background(Color(0xFFC2185B)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Shield, null, tint = PureWhite, modifier = Modifier.size(12.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MiniLine(Color(0xFFC2185B), 0.85f)
                MiniLine(Color(0xFF6B5B5B), 0.95f)
                MiniLine(GreenAccent, 0.65f)
            }
        }
    }
}

@Composable
private fun LalpurjaMapLogo() {
    // Inspired by Nagarik App Malpot tile — map plot sheet with crimson location pin!
    Surface(
        modifier = Modifier.width(44.dp).height(44.dp),
        shape = RoundedCornerShape(8.dp),
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(1.2.dp, GreenAccent.copy(alpha = 0.6f))
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            Canvas(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(5.dp)).background(Color(0xFFEAF7EF))) {
                // Land plot grid lines
                drawLine(GreenAccent.copy(alpha = 0.38f), Offset(0f, size.height * 0.62f), Offset(size.width, size.height * 0.44f), strokeWidth = 1.6f)
                drawLine(GreenAccent.copy(alpha = 0.38f), Offset(size.width * 0.32f, 0f), Offset(size.width * 0.56f, size.height), strokeWidth = 1.6f)
                drawLine(GreenAccent.copy(alpha = 0.38f), Offset(size.width * 0.72f, 0f), Offset(size.width * 0.86f, size.height * 0.72f), strokeWidth = 1.4f)
            }
            Icon(
                Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = CrimsonPrimary,
                modifier = Modifier.size(20.dp).align(Alignment.Center).offset(y = (-2).dp)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(GreenAccent)
                    .padding(vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("MALPOT", color = PureWhite, fontSize = 4.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BankCardLogo() {
    Surface(
        modifier = Modifier.width(50.dp).height(34.dp),
        shape = RoundedCornerShape(6.dp),
        color = CrimsonPrimary,
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(CrimsonDeep, CrimsonPrimary, CrimsonBright)))
                .padding(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(width = 10.dp, height = 8.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFFDE68A), GoldAccent)))
            )
            Icon(
                Icons.Outlined.AccountBalance,
                contentDescription = null,
                tint = PureWhite.copy(alpha = 0.9f),
                modifier = Modifier.size(13.dp).align(Alignment.TopEnd)
            )
            Row(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                repeat(4) {
                    Box(Modifier.width(7.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(PureWhite.copy(alpha = 0.85f)))
                }
            }
        }
    }
}

@Composable
private fun GenericFolderLogo(isCustom: Boolean) {
    Box(modifier = Modifier.width(48.dp).height(38.dp)) {
        // Folder back tab
        Box(
            modifier = Modifier
                .width(22.dp)
                .height(10.dp)
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .background(CrimsonDeep)
        )
        // Peeking white sheet
        Surface(
            modifier = Modifier
                .width(38.dp)
                .height(22.dp)
                .align(Alignment.TopCenter)
                .offset(y = 4.dp),
            shape = RoundedCornerShape(3.dp),
            color = PureWhite,
            border = BorderStroke(0.6.dp, Color(0xFFD6CACA))
        ) {}
        // Folder front body
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(29.dp)
                .align(Alignment.BottomCenter),
            shape = RoundedCornerShape(6.dp),
            color = CrimsonPrimary,
            shadowElevation = 2.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(CrimsonBright, CrimsonPrimary))),
                contentAlignment = Alignment.Center
            ) {
                if (isCustom) {
                    Icon(Icons.Outlined.FolderSpecial, null, tint = GoldSoft, modifier = Modifier.size(16.dp))
                } else {
                    Box(Modifier.width(18.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(PureWhite.copy(alpha = 0.7f)))
                }
            }
        }
    }
}

@Composable
private fun AddCustomLogo() {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(PureWhite)
            .border(1.2.dp, CrimsonPrimary.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Outlined.Add, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun MiniLine(color: Color, widthFraction: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(2.2.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(color)
    )
}

@Composable
private fun NepalMiniFlag(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, size.height * 0.42f)
            lineTo(size.width * 0.38f, size.height * 0.42f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path, color = PureWhite)
        drawPath(path, color = Color(0xFF003893), style = Stroke(width = 1.1f))
    }
}
