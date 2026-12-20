#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec4 ColorModulator;
uniform vec4 Disc; // phase (-1 for sun), angle, transformation, eyelid / lunar surge / crimson plane scale
uniform vec4 Sole; // age, growth, impact pulse, sole moon enabled
uniform vec4 Mirror; // silvering, thread tension, release ripple, portrait opacity
uniform vec4 Crimson; // age, blend, tangent of moon radius, relative elevation
uniform vec4 Gaze; // turn in UV space, focus, pulse
uniform vec4 Suns; // quad half-width, disc offset, third disc rise, blessing
uniform vec4 Flare; // charge on each axis, three-body orbit phase
in vec2 texCoord0;
out vec4 fragColor;

// RGB adds light, alpha covers the background. This keeps vanilla's bright halo and a truly dark pupil.
vec3 light(vec4 sampleColor) {
    return sampleColor.rgb * sampleColor.a;
}

float band(float d, float w) {
    return 1.0 - smoothstep(w - .35, w + .35, abs(d));
}

vec4 sun(vec2 p) {
    float c = cos(Disc.y), s = sin(Disc.y);
    vec2 q = mat2(c, -s, s, c) * p;
    vec3 original = light(texture(Sampler0, .5 + q/128.0));
    float change = Disc.z;
    if (change <= 0.0) return vec4(original, 0.0);

    float r = length(p);
    float angle = atan(p.y, p.x + .00001);
    float pulse = Gaze.w;
    float lid = Disc.w;
    vec2 a = abs(p);
    // Leave the original rotating compass at the edge, with a second broken ring of light.
    vec3 corona = original * smoothstep(23., 28., r) * vec3(1., .76, .60);
    float spokes = abs(sin(12.*angle));
    float fire = .35 + .25*sin(16.*angle + pulse) + .2*cos(37.*angle - 2.*pulse);
    float ray = band(spokes*r, 1.9) * (1.-smoothstep(31., 41.+fire*9., r));
    float arc = band(r - 25. - 1.5*lid, .85) * smoothstep(.15, .52, abs(sin(4.*angle)));
    corona += vec3(1., .27, .025) * (arc + ray*smoothstep(26., 31., r));
    corona += vec3(.95, .12, .014) * (.6+fire) * (1.-smoothstep(20., 54., r));
    corona += vec3(1., .44, .025) * band(r-41., .40) * smoothstep(.4, .7, abs(sin(4.*angle)));

    // An almond opens from the horizontal crack. The upper and lower rims meet at two fixed tips.
    float t = a.x/36.;
    float edge = a.y - lid*17.5*(1.-t*t);
    float end = 1. - smoothstep(35., 38., a.x);
    float aperture = (1.-smoothstep(-.4, .4, edge)) * end;
    float rim = band(edge, 1.05) * end;
    float halo = exp(-.35*abs(edge))*end;
    float innerArc = band(edge-4., .45) * (1.-smoothstep(.66, 1., t)) * lid;
    vec3 line = vec3(1., .81, .31)*rim + vec3(.85, .29, .045)*(halo+innerArc);
    line += vec3(.84, .40, .08) * band(a.y, .5) * smoothstep(29., 37., a.x) * (1.-smoothstep(37., 57., a.x));

    vec2 iris = p - vec2(15., 7.) * Gaze.xy;
    float radius = length(iris);
    float phi = atan(iris.y, iris.x + .00001);
    float stria = sin(phi*31. + radius*.34) * sin(phi*17. - radius*.25);
    float ember = .55 + .22*stria + .13*sin(phi*62.) + .10*pulse;
    vec3 inside = vec3(.047, .012, .033) + vec3(.42, .043, .006)*exp(-abs(radius-15.)*.22);
    vec3 gold = mix(vec3(.89, .17, .015), vec3(1., .89, .25), ember);
    gold *= .62 + .4 * (1. - smoothstep(8., 14., radius));
    inside = mix(inside, gold, 1.-smoothstep(12.7, 13.4, radius));
    inside += vec3(1., .71, .24) * (band(radius-13.4, .58) + .65*band(radius-15.5, .36));
    // Contract on acquisition, then breathe. The vertical cut and two glints travel with the iris.
    float width = 6.7 - 3.6*Gaze.z + .48*pulse;
    float slit = abs(iris.x) - width*(1. - pow(abs(iris.y)/11.8, 1.55));
    inside += vec3(.97, .58, .24) * band(slit-.4, .8);
    inside = mix(vec3(.014, .006, .026), inside, smoothstep(-.4, .4, slit));
    vec2 glint = abs(iris + vec2(4., 5.));
    inside += vec3(1., .99, .81) * (1.-smoothstep(1.8, 2.35, glint.x + .65*glint.y));
    inside += vec3(.96, .76, .42) * (1.-smoothstep(.6, 1.15, length(iris-vec2(4., 5.))));

    vec3 eye = mix(corona, inside, aperture) + line;
    return vec4(mix(original, eye, change), aperture*change);
}

// The same eight basins as the atlas, now with stepped rims and terraced floors.
const vec3 basins[8] = vec3[8](
    vec3(-12,-9,7),vec3(-5,-14,4),vec3(16,-9,4),vec3(-19,6,3),
    vec3(8,9,6),vec3(16,13,3),vec3(-9,18,3),vec3(2,-4,2));

float regolith(vec2 cell) {
    vec3 h = fract(vec3(cell.xyx)*vec3(.1031,.1030,.0973));
    h += dot(h,h.yzx+33.33);
    return fract((h.x+h.y)*h.z);
}

float highlands(vec2 p) {
    vec2 i = floor(p), t = smoothstep(vec2(0.),vec2(1.),fract(p));
    return mix(mix(regolith(i),regolith(i+vec2(1,0)),t.x),
               mix(regolith(i+vec2(0,1)),regolith(i+1.),t.x),t.y);
}

vec3 surface(vec2 p, float r) {
    vec2 q = (floor(p*5.)+.5)*.2;
    float z = sqrt(max(0., 784.-r*r));
    float phase = Disc.x*.7853981634;
    if (Crimson.y > 0.) phase = (mod(Disc.x+4.,8.)-4.)*.7853981634*smoothstep(786.,864.,Crimson.x);
    if (Sole.w > 0.) phase = (mod(Disc.x+4.,8.)-4.)*.7853981634*(1.-smoothstep(0.,.77,Sole.y));
    float day = z*cos(phase)-p.x*sin(phase);
    float lit = smoothstep(-.65,1.,day);
    float grain = regolith(floor(q*5.));
    // Large cool basalt plains, blocky terraces and a scattering of small impact pits.
    vec2 land = q*.145 + vec2(.6,3.);
    float hills = highlands(land)*.67 + highlands(land*2.3)*.22 + highlands(q)*.11;
    float sea = 1.-smoothstep(.38,.46,hills + .055*(grain-.5));
    float albedo = .66 + .34*hills + .065*grain + .055*regolith(floor(q*1.25)) - .17*sea;
    vec2 cell = floor(q*.22);
    float pick = regolith(cell);
    if (pick > .56) {
        vec2 local = fract(q*.22) - .24 - .52*vec2(regolith(cell+9.),regolith(cell-3.));
        float d = length(local)/(.045+.116*regolith(cell-4.));
        if (d < 1.) albedo -= .16;
        else if (d < 1.45) albedo += local.y < 0. ? .14 : -.1;
    }
    for (int i=0; i<8; ++i) {
        vec2 d = q-basins[i].xy;
        float radius = basins[i].z;
        float dist = dot(d,d);
        if (dist > 2.1*radius*radius) continue;
        float f = sqrt(dist)/radius + .085*(grain-.5) + .14*(hills-.5);
        float slope = dot(d,vec2(.48,.74))/radius;
        if (f < .76) albedo = albedo*.83 - .10 - .10*slope;
        else if (f < .92) albedo += .29*slope - .12;
        else if (f < 1.05) albedo += .14 - .27*slope;
        else if (f < 1.13) albedo -= .09;
        else albedo += .1*grain;
    }
    vec3 earth = mix(vec3(.056,.102,.205),vec3(.16,.31,.50),z/28.);
    vec3 ice = mix(vec3(.29,.59,.87),vec3(.76,.91,1.),sqrt(max(0.,day/28.)));
    vec3 color = mix(earth,ice,lit)*clamp(albedo,.26,1.2);
    color.rg *= 1. - vec2(.18,.08)*sea;
    color += vec3(.2,.46,.61)*(1.-smoothstep(.0,1.,abs(day)))*.55;
    color += vec3(.38,.69,.93)*smoothstep(25.,28.,r)*(.45+.55*lit);
    return color;
}

// Each companion uses its own UV cell within the same sky draw. X encodes the
// companion, Y the amount of tearing. Negative U is the curved dust wake.
vec4 stolenMoon(vec2 uv) {
    if (uv.x < 0.) {
        float wake = clamp(-1.-uv.x,0.,1.);
        float thread = exp(-13.*abs(uv.y)) + .33*exp(-4.*abs(uv.y-.52));
        return vec4(vec3(.23,.56,1.)*wake*(thread+.23)*(1.-uv.y*uv.y),0.);
    }
    vec2 cell = floor(uv*.25+.5);
    vec2 q = uv-4.*cell;
    float id = cell.x-1., pull = cell.y/128.;
    float split = smoothstep(-.8,.6,q.x)*pull;
    q.y += split*.26*sin(q.x*5.+id);
    q.x += split*.24*sin(floor(16.*q.y)*4.+id);
    float r = length(q);
    if (r > 1.65) discard;
    float phase = float[7](0.,1.,5.,2.,7.,6.,3.)[int(id)%7]*.78539816;
    float h = sqrt(max(0.,1.-r*r));
    float day = h*cos(phase) - q.x*sin(phase);
    float lit = smoothstep(-.025,.07,day);
    float ice = .65+.32*h+.12*regolith(floor(q*18.));
    vec3 tint = mix(vec3(.57,.79,1.),vec3(1.,.89,.70),.5+.5*cos(id*2.3));
    vec3 color = mix(vec3(.05,.095,.20),tint*ice,lit);
    color += tint*(.45*band(10.*r-9.8,.28)+.28*exp(-28.*abs(day)));
    float mask = 1.-smoothstep(.975,1.015,r);
    float tear = step(.72,regolith(floor(q*vec2(4.,16.)))) * split;
    mask *= 1.-tear;
    float rim = exp(-6.*abs(r-1.))*.55;
    return vec4(color*mask + tint*(rim+.20*tear),mask);
}

// A chip of a crescent, seated in one of two irregular rows in the curved fissure.
// The cut edge bows toward one side. The last sliver catches the light first.
vec3 crescent(float u, float height, float count, float seed, float emerge) {
    float cell = clamp(u*.5+.5,0.,.9999)*count;
    float i = floor(cell);
    float variation = regolith(vec2(i,seed));
    float v = height/max(.001,emerge*(.33+.33*variation));
    float x = fract(cell)-.5;
    float bend = (.32+.11*variation)*v*v;
    x -= (mod(i+seed,3.) < 1. ? 1. : -1.)*(bend-.12);
    float edge = .46 - .35*v - .1*v*v;
    float d = min(edge-abs(x), min(1.-v,v+.04));
    float mask = smoothstep(-.042,.03,d);
    vec3 enamel = mix(vec3(.19,.36,.56),vec3(.95,1.,1.),smoothstep(.0,.67,v));
    enamel += vec3(.27,.45,.61)*exp(-16.*abs(d));
    return enamel*mask*emerge;
}

vec3 grin(vec3 body, vec2 p, float r) {
    float age = Sole.x;
    float hold = 1.-smoothstep(670.,675.,age);
    float open = smoothstep(520.,557.,age)*hold;
    float focus = smoothstep(518.,558.,age)*hold;
    // The satellites first settle into crater shadows. Steep inner corners come last.
    vec2 eye = vec2(abs(p.x)-10.5,p.y-7.8-.18*(abs(p.x)-10.5));
    float orbit = length(eye/vec2(6.6,5.7));
    float socket = 1.-smoothstep(.42,1.46,orbit+.13*highlands(p*.76));
    body *= 1.-focus*(.18+.82*socket);
    body += vec3(.03,.12,.21)*focus*band(orbit*9.-8.1,.22)*smoothstep(.1,4.,eye.y);
    // The left fault runs ahead of the right, curling further up the limb.
    float x = (p.x+.8)/21.8;
    float left = smoothstep(486.,527.,age);
    float right = smoothstep(509.,546.,age);
    float spread = smoothstep(-left-.018,-left+.018,x)*(1.-smoothstep(right-.018,right+.018,x));
    float fault = .38*(highlands(p*1.7)-.5)+.12*sin(p.x*3.);
    float curl = smoothstep(571.,662.,age)*smoothstep(.12,.94,-x)*hold;
    float seam = -12. + 10.7*x*x - 1.46*x + fault + .84*curl;
    float y = p.y-seam;
    float span = max(0.,1.-x*x);
    float gap = (.15+5.3*open*pow(span,.76)) * hold;
    float lip = abs(y+.21*gap)-gap;
    float cut = spread*hold*smoothstep(486.,491.,age);
    body *= 1.-cut*.68*exp(-.69*max(lip,0.));
    body += vec3(.34,.54,.72)*cut*band(lip-.47,.1)*smoothstep(0.,1.,y);
    if (lip < .17 && cut > 0.) {
        float v = (gap*.79-y)/max(.001,2.*gap);
        float reveal = smoothstep(539.,558.,age)*open;
        vec3 teeth = crescent(x,v,12.,2.,reveal) + crescent(x,1.-v,8.,9.,reveal*.86);
        float edge = 1.-smoothstep(-.07,.14,lip);
        vec3 abyss = vec3(.003,.006,.024)+teeth*smoothstep(0.,.13,span);
        body = mix(body,abyss,cut*edge);
    }
    return body;
}

vec4 closeMoon(vec2 p, float r) {
    float edge = 1.-smoothstep(27.92,28.08,r);
    float dist = max(0.,r-28.);
    vec3 glow = vec3(.17,.47,.93) * (.42+.28*Disc.w) * exp(-dist*.15);
    glow += vec3(.42,.82,1.) * (.30+.26*Disc.w) * exp(-dist*1.42);
    if (r < 28.1) {
        vec3 body = surface(p,r) + vec3(.085,.128,.16)*Disc.w;
        if (Sole.w > 0.) {
            body *= .86+.25*Sole.y;
            if (Sole.x >= 486. && Sole.x < 675.) body = grin(body,p,r);
            // Each meal leaves one almost invisible fracture. The fissures deepen at recognition.
            if (r > 16.) {
                float a = atan(p.y,p.x);
                float radial = 20.*(a/6.2831853+.5)+.11*highlands(p)-r*.021;
                float order = mod(7.*floor(radial),20.);
                float trace = smoothstep(order,order+1.,Sole.y*20.);
                float line = 1.-smoothstep(.004,.022,abs(fract(radial)-.5));
                float deepen = smoothstep(518.,558.,Sole.x)*(1.-smoothstep(670.,675.,Sole.x));
                body *= 1.-(.15+.42*deepen)*line*smoothstep(16.,26.,r)*trace;
            }
        }
        return vec4(mix(glow,body,edge),edge);
    }
    // Broken astrolabe arcs and radial graduations replace the distant pixel-wide strokes.
    float angle = atan(p.y,p.x);
    float arcs = smoothstep(.18,.23,abs(sin(angle*2.)));
    float track = arcs*(.45*band(r-34.,.18) + .22*band(r-34.65,.12));
    float ticks = (1.-smoothstep(.03,.10,abs(sin(8.*angle)))) * band(r-37.4,1.65);
    float minor = (1.-smoothstep(.08,.18,abs(sin(32.*angle)))) * band(r-36.5,.6);
    float wave = band(r-(34.+9.*Disc.w),.19)*Disc.w;
    vec2 e = mat2(2.,1.,-1.,2.)*p/sqrt(5.);
    float orbit = band(length(e*vec2(1.,3.))-49.,.27);
    glow += vec3(.39,.78,1.)*(track+.74*ticks+.25*minor+.54*wave+.42*orbit);
    if (Sole.w > 0.) {
        float dark = smoothstep(445.,486.,Sole.x)*(1.-smoothstep(674.,698.,Sole.x));
        glow *= 1.-.72*dark;
        glow += vec3(.17,.35,.8)*Sole.y*exp(-dist*.23);
    }
    return vec4(glow*(1.-smoothstep(55.,63.,r)),0.);
}

// Original orbit in the 128 px lunar tile: semiaxes 50 and 50/3, inclined by atan(-1/2).
vec4 mirrorGlass(vec2 p, float r) {
    vec3 ice = vec3(.65,.88,1.);
    float edge = abs(r-28.);
    float tension = Mirror.y;
    float wave = (1.-Mirror.z)*36.;
    float theta = atan(p.y,p.x+.00001);
    float facet = cos(theta*16.);
    vec3 glow = vec3(.19,.44,.81)*exp(-edge*.23);
    glow += ice*(.53*exp(-edge*1.6) + .23*pow(max(facet,0.),8.)*exp(-edge*.36));
    glow += ice*Mirror.z*(.20 + .73*band(r-wave,.4))*exp(-max(0.,r-30.)*.27);
    if (r > 32.) return vec4(glow,0.);

    // Thin concentric silver inlays, with a pair of winding scales closing towards the top.
    float arc = abs(atan(p.x,p.y+.0001))/3.141593;
    float wind = smoothstep(1.-tension-.018,1.-tension+.018,arc);
    float tickMark = smoothstep(.84,.99,cos(theta*80.));
    glow += ice*(.55*band(r-27.8,.28)+.27*band(r-25.4,.07)+.34*band(r-30.3,.06));
    glow += mix(ice,vec3(.94,.68,.82),wind)*(.23+.74*wind)*tickMark*band(r-29.2,.62);
    glow += ice*pow(max(0.,cos(theta*8.)),64.)*band(r-30.4,1.2);
    if (r > 28.) return vec4(glow,0.);

    vec3 face = mix(vec3(.027,.042,.116),vec3(.20,.39,.56),smoothstep(-14.,28.,p.y));
    face += vec3(.18,.35,.49)*exp(-.42*edge) + vec3(.1,.04,.18)*tension;
    float streak = p.x-.5*p.y;
    face += ice*(.09*band(streak+13.,3.8)+.10*band(streak+7.8,.4)+.06*band(streak-16.,1.5));
    // Strings hang from the rim. Slack recedes separately on the viewer's own clock.
    for (int i=0; i<3; i++) {
        float endY = float[3](17.,1.,-11.)[i];
        float anchor = float[3](4.,12.,19.)[i];
        float hand = float[3](3.,7.,3.)[i];
        float u = clamp((p.y-endY)/(sqrt(784.-anchor*anchor)-endY),0.,1.);
        float x = mix(hand,anchor,u)+3.8*(1.-tension)*sin(3.14159*u);
        float strand = band(abs(p.x)-x,.035+.14*tension)*step(endY,p.y);
        float bead = length(vec2(abs(p.x)-x,p.y-endY));
        face += ice*(strand+.82*(1.-smoothstep(.13,.60,bead)))*(.23+.55*tension)*Mirror.w;
    }
    if (Mirror.w > 0. && r < 25.6) {
        // The render target is upright. Only reverse the horizontal axis, including the held hand.
        vec2 uv = .5 + vec2(-p.x,p.y)/56.;
        vec4 figure = texture(Sampler1,uv);
        vec2 dx = vec2(.005,0.);
        float around = max(max(texture(Sampler1,uv+dx).a,texture(Sampler1,uv-dx).a),
                           max(texture(Sampler1,uv+dx.yx).a,texture(Sampler1,uv-dx.yx).a));
        vec3 tint = mix(figure.rgb,ice*dot(figure.rgb,vec3(.27,.6,.13)),.08+.35*tension);
        face = mix(face,tint*1.13,figure.a*Mirror.w);
        face += ice*.73*max(0.,around-figure.a)*Mirror.w;
    }
    return vec4(face+glow,1.);
}

vec4 moon(vec2 p) {
    vec2 pixel = floor(p)+.5;
    vec2 uv = mat2(2., 1., -1., 2.) * pixel / sqrt(5.);
    vec3 base = light(texture(Sampler0, texCoord0));
    // Uncover just the two original diamond markers. Leave the atlas intact for the court projection.
    if (abs(abs(uv.x)-49.) + abs(uv.y) < 4.) {
        float a = float[8](110.,99.,82.,58.,38.,58.,82.,99.)[int(Disc.x)];
        float ring = abs(length(uv*vec2(1.,3.))-50.);
        float glow = max(0., (61.-length(pixel))/33.);
        base = ring < 1.3 ? vec3(95,186,245)*(a+70.)/65025. : vec3(67,136,239)*a*glow*glow/65025.;
    }
    vec4 result = vec4(base, 0.);
    float r = length(p);
    if (Disc.z > 0.) result = mix(result,closeMoon(p,r),Disc.z);
    if (Mirror.x > 0.) result = mix(result,mirrorGlass(p,r),Mirror.x);
    if (Sole.w > 0. && Sole.z > 0.) {
        float wave = band(r-(28.+(1.-Sole.z)*14.),.31);
        result.rgb += vec3(.28,.47,.72)*Sole.z*(.72*wave+.4*exp(-.25*abs(r-28.))
                + .11*(1.-smoothstep(30.,53.,r)));
    }
    float seat = smoothstep(498.,553.,Sole.x)*(1.-smoothstep(673.,695.,Sole.x))*Sole.w;
    float stare = smoothstep(558.,570.,Sole.x)*(1.-smoothstep(670.,675.,Sole.x))*Sole.w;
    for (int i=0; i<2; ++i) {
        vec2 orbit = vec2(cos(Disc.y), sin(Disc.y)) * (i == 0 ? 1. : -1.);
        vec2 center = mat2(2., -1., 1., 2.) * (orbit*vec2(49., 49./3.)) / sqrt(5.);
        float side = i == 0 ? 1. : -1.;
        vec2 socket = vec2(side*(11.9-1.4*stare),8.55-.75*stare);
        center = mix(center,socket,seat);
        center = mix(center,vec2(side*39.,0.),Mirror.x);
        vec2 d = p-center;
        float z = orbit.y;
        float visible = z < 0. ? smoothstep(27.6, 28.4, r) : 1.;
        visible = mix(visible,1.,smoothstep(0.,.25,seat));
        float size = 3.8 + 1.25*z + Disc.z*(1.1*z-.55);
        float star = abs(dot(d, vec2(2., -1.))) + abs(dot(d, vec2(1., 2.)));
        float dist = star / sqrt(5.);
        dist = mix(dist,abs(d.x)+.78*abs(d.y),seat);
        size = mix(size,2.35-1.05*stare,seat);
        float core = 1. - smoothstep(size-.55, size+.15, dist);
        float rim = 1. - smoothstep(size+.4, size+1.15, dist);
        float halo = max(0., 1. - length(d)/11.);
        vec3 gem = mix(vec3(.006, .107, .246), vec3(.59, .90, 1.), core);
        gem += vec3(.52, .6, .7) * (1. - smoothstep(.3, 1.1, dist/size));
        if (Disc.z > 0.) {
            vec2 tangent = normalize(mat2(2.,-1.,1.,2.)*vec2(-orbit.y,orbit.x/3.));
            float behind = max(0.,-dot(d,tangent));
            float across = abs(dot(d,tangent.yx*vec2(-1.,1.)));
            float trail = exp(-.15*behind - .76*across)*smoothstep(0.,2.,behind);
            result.rgb += vec3(.16,.54,1.)*trail*Disc.z*visible*(1.-smoothstep(54.,62.,r))*(1.-seat)*(1.-Mirror.x);
            gem *= 1.-.60*Disc.z*smoothstep(.18,.96,dist/size);
        }
        result.rgb = mix(result.rgb, gem, rim*visible);
        result.rgb += vec3(.12, .41, .9)*halo*halo*visible*(1.-.75*seat);
        if (seat > 0.) {
            float glint = exp(-6.*abs(d.y)-.4*abs(d.x))+exp(-5.*abs(d.x)-.65*abs(d.y));
            result.rgb += vec3(.45,.85,1.)*stare*glint*(1.+.22*cos((Sole.x-570.)*.11));
        }
        result.a = max(result.a, rim*visible);
    }
    return result;
}

// Three points chase one another around a figure eight behind the hidden third sun.
vec3 orbit(vec2 p) {
    vec2 q = p/vec2(68., 26.);
    float f = 4.*q.x*q.x*(1.-q.x*q.x) - q.y*q.y;
    vec2 gradient = vec2(8.*q.x*(1.-2.*q.x*q.x)/68., -2.*q.y/26.);
    float distanceToLine = abs(f)/max(.001,length(gradient));
    vec3 lightTrail = vec3(1.,.63,.21) * (.39*band(distanceToLine,.14)+.17*exp(-distanceToLine));
    for (int i=0; i<3; ++i) {
        float a = Flare.w + 2.0943951*float(i);
        vec2 d = abs(p - vec2(68.*sin(a),26.*sin(2.*a)));
        float star = 1.-smoothstep(.85,1.35,d.x+.63*d.y);
        lightTrail += vec3(1.,.85,.54) * (star + .87*exp(-.52*length(d)));
    }
    return lightTrail;
}

// Keep the original scale on a wider, single solar quad. During division sample only
// the nearest disc so overlapping pupils stay dark and the halo never doubles in brightness.
vec4 solar(vec2 p) {
    float side = Suns.y > 0. && p.x > 0. ? 1. : -1.;
    vec2 local = p - vec2(side*Suns.y, 0.);
    float charge = side < 0. ? Flare.x : Flare.y;
    float blue = side > 0. ? smoothstep(0., 34., Suns.y) : 0.;
    float rise = Suns.z;
    if (rise > 0.) {
        vec2 center = (p - vec2(0., 22.*(1.-rise))) / rise;
        if (dot(center,center) < dot(local,local)) {
            local = center;
            blue = -.75;
            charge = Flare.z;
        }
    }
    vec2 q = local * (64./30.);
    float r = length(q);
    if (r >= 63. && rise == 0.) discard;
    vec4 col = r < 63. ? sun(q) : vec4(0.);
    col.rgb *= 1. + blue*vec3(-.03, .17, .46);
    if (rise > 0.) col.rgb += orbit(p)*smoothstep(31.,54.,r)*rise;
    if (charge > 0.) {
        float ring = band(r - mix(53., 17., charge), 1.);
        float crossLight = exp(-1.6*abs(q.y)) * (1.-smoothstep(37.,60.,r));
        col.rgb += vec3(1.,.74,.31) * charge * (ring + crossLight + 2.*exp(-.08*r));
    }
    if (Suns.w > 0.) {
        float rays = pow(abs(cos(8.*atan(q.y,q.x+.00001) + Gaze.w*.25)), 8.);
        float glow = (1.-smoothstep(20.,61.,r)) * (.42 + .55*rays);
        col.rgb += vec3(1.,.75,.31) * (glow + band(r-49., .65)) * Suns.w;
    }
    return col;
}

#moj_import <mathmaster:crimson.glsl>

void main() {
    vec4 color;
    if (Disc.x < 0.) {
        color = solar((texCoord0-.5)*(2.*Suns.x));
    } else if (Sole.w > 0. && (texCoord0.x < 0. || texCoord0.x > 1.)) {
        color = stolenMoon(texCoord0);
    } else {
        vec2 p = (fract(texCoord0*vec2(4.,2.))-.5)*128.;
        if (Crimson.y > 0.) {
            color = crimsonSky(p);
            if (Crimson.y < 1.) color = mix(dot(p,p) >= 63.*63. ? vec4(0.) : moon(p),color,Crimson.y);
        } else {
            if (dot(p,p) >= 63.*63.) discard;
            color = moon(p);
        }
    }
    fragColor = vec4(color.rgb*ColorModulator.rgb, color.a)*ColorModulator.a;
}
