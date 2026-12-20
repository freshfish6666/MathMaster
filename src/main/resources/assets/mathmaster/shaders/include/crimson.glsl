// A sky-space tide. All coordinates come from the moon plane, never from screen pixels.
// Crimson.xyzw: world age, blend from the atlas, tan(angular radius), angular shift.
const vec3 scarlet = vec3(1.,.044,.079);
const vec3 fire = vec3(1.,.343,.175);

float undertow(vec2 p) {
    mat2 m = mat2(1.66,-1.26,1.26,1.66);
    return .57*highlands(p) + .29*highlands(m*p+7.) + .14*highlands(m*m*p-4.);
}

// Dark basins, luminous curling shelves and tiny concentric boils surfacing between them.
vec3 redSea(vec2 p, float r, float age, float surge, float rise) {
    float t = age*.018;
    float z = sqrt(max(0.,1.-r*r));
    vec2 b = p/(.58+.42*z);
    b += rise*.23*vec2(b.x,-2.+b.y);
    float a = .32*sin(3.*r-t*.38)+rise*(1.-r)*2.;
    b = mat2(cos(a),-sin(a),sin(a),cos(a))*b;
    vec2 tide = vec2(.13*t,-.31*t-.25*surge);
    vec2 warp = vec2(undertow(b*3.+tide),undertow(b*3.-tide+21.))-.5;
    b += (.47+.23*surge)*warp;
    float n = undertow(6.*b+tide);
    float fine = undertow(23.*b-tide*.6+1.7*n);
    float v = n+.20*(fine-.5);
    float wave = abs(sin(17.*v+2.*fine+t*.67));
    float froth = pow(max(0.,1.-wave),3.)*smoothstep(.25,.68,v);
    float pulse = .5+.5*cos(4.7*r-age*.074);
    vec3 c = mix(vec3(.123,.002,.037),vec3(.81,.012,.049),smoothstep(.22,.72,v));
    c += vec3(.28,.037,.011)*smoothstep(.50,.69,v) + fire*(.38+.45*surge)*froth;
    c *= (.77+.27*pulse+.12*surge)*(.72+.37*z);
    c += scarlet*.29*pow(1.-z,1.4);
    if (surge > 0.) {
        vec2 f = (p+.046*warp)*19.;
        float seed = regolith(floor(f));
        float life = fract(age*.028+seed*13.);
        vec2 d = fract(f)-.5+.33*vec2(seed-.5,regolith(floor(f)+5.)-.5);
        float radius = length(d);
        float boil = (1.-smoothstep(.013,.080,abs(radius-.32*life)))*sin(life*3.14159);
        c += fire*(boil+.36*exp(-12.*radius))*smoothstep(.55,.9,seed)*surge;
    }
    return c;
}

// Lids part independently. Until the sudden collective fixation, each iris looks elsewhere.
vec3 watch(vec3 base, vec2 q, float birth, float seed, float size, float t) {
    if (t < birth || abs(q.x)>1.34 || abs(q.y)>.91) return base;
    float gaze = smoothstep(645.,653.,t);
    float awake = smoothstep(birth,birth+mix(11.,29.,size),t)
                * (1.-smoothstep(740.+seed*25.,750.+seed*25.,t));
    if (awake <= 0.) return base;
    float bend = q.y+.094*q.x*q.x;
    float lid = abs(bend)-(.48+.036*sin(t*.14+seed*34.))*(1.-q.x*q.x)*awake;
    float aa = mix(.054,.008,size);
    float mask = 1.-smoothstep(-aa,aa,lid);
    vec3 glow = fire*.64*exp(-14.*abs(lid)) + scarlet*.25*exp(-3.*abs(lid));
    base = mix(base,vec3(.044,.001,.019),awake*(1.-smoothstep(.02,.20,lid)));
    vec3 rim = fire*(1.-smoothstep(aa,aa*2.8,abs(lid-.035)));
    vec2 dart = vec2(.38*sin(t*.068+seed*48.),.13*cos(t*.061+seed*16.));
    vec2 pupil = q-mix(dart,vec2(0.,-.028),gaze);
    float d = length(pupil);
    float spoke = cos(32.*atan(pupil.y,pupil.x+.00001)+d*12.);
    vec3 white = mix(vec3(.66,.049,.043),vec3(1.,.89,.63),smoothstep(.0,.23,-lid));
    vec3 iris = mix(vec3(1.,.57,.14),vec3(.59,.013,.012),smoothstep(.08,.33,d));
    iris += vec3(.13,.068,.017)*spoke;
    iris *= .35+.65*(1.-smoothstep(.27,.31,d));
    vec3 eye = mix(iris,white,smoothstep(.31-aa,.32+aa,d));
    float slit = length(pupil*vec2(1.55+1.28*gaze,1.));
    eye = mix(vec3(.012,.001,.021),eye,smoothstep(.229-aa,.239+aa,slit));
    eye += vec3(.97,.94,.8)*(1.-smoothstep(.046,.072+aa,length(pupil-vec2(-.096,.146))));
    return mix(base+awake*(glow+rim),eye,mask);
}

// The sea folds up into a translucent mantle, spreading out of the same narrow throat
// that drains the moon. Rows of openings follow its curved folds, without a human outline.
vec4 mantle(vec2 v, float t, float lift) {
    float fade = 1.-smoothstep(752.,799.,t);
    if (lift<=0. || fade<=0.) return vec4(0.);
    float h = v.y+.27;
    float side = abs(v.x);
    float front = smoothstep(-.10,.10,1.16*lift-h-.22*side);
    if (front==0. || h < -.48) return vec4(0.);
    float u = t*.014;
    float slow = 1.-smoothstep(616.,645.,t);
    float drift = u-.013*max(0.,t-638.)*(1.-slow);
    float swell = .012*sin(23.*v.y-drift*3.)+.026*sin(11.*v.y+drift);
    float width = .053+.77*smoothstep(-.05,.41,h)+swell;
    float canopy = .86-.31*side+.105*cos(side*10.+.16*sin(drift));
    vec2 flow = vec2(v.x*6./sqrt(.052+width*width),h*3.7-drift);
    float f = undertow(flow);
    float n = undertow(flow*vec2(3.1,1.57)+vec2(2.*f,.46*drift));
    float silk = pow(.5+.5*cos(11.*flow.x+12.*f+7.*n),3.);
    float fringe = .14*(n-.5)+.11*(f-.5)+.13*sin(23.*side+drift+h*4.)*smoothstep(.21,.65,side);
    float edge = min(width-side+fringe,canopy-h+fringe+.094*silk);
    float skirt = smoothstep(-.18,.06,h);
    float body = smoothstep(-.095,.04,edge);
    float aura = exp(-10.*abs(edge));
    vec3 ink = mix(vec3(.042,.001,.024),vec3(.51,.008,.052),smoothstep(.2,.78,f*.5+n*.5));
    ink += scarlet*(.18*silk+.27*aura+.20*pow(n,4.));
    vec3 c = ink*body+scarlet*.15*aura;
    float alpha = body*.94;
    // Two nested arcs of light, broken into luminous segments along each current.
    vec2 local = v-vec2(0.,.161);
    float arch = length(local*vec2(.75,1.))+.011*(f-.5);
    float strokes = exp(-240.*abs(arch-.264))+.67*exp(-310.*abs(arch-.275));
    c += fire*(.58*strokes*(.36+.64*n)+.085*exp(-25.*abs(arch-.264)));
    float inner = 1.-smoothstep(.16,.25,arch);
    c *= 1.-.65*inner;
    if (t >= 504. && t <= 775.) {
        // One lattice lookup per fragment. Distant, small apertures open first.
        vec2 curved = vec2(asin(v.x),v.y-.17*v.x*v.x+.016*cos(13.*v.x+drift));
        float row = floor(curved.y*11.);
        float stepX = .096+.044*regolith(vec2(row,3.));
        vec2 grid = vec2(curved.x/stepX+fract(row*.5),curved.y*11.);
        vec2 cell = floor(grid);
        float seed = regolith(cell+31.);
        vec2 mid = cell+.5+vec2(.114,.22)*(seed-.5);
        vec2 coord = (grid-mid)*vec2(1.,.091/stepX);
        float scale = .178+.205*regolith(cell-22.);
        float roll = .24*v.x+seed*.66-.33;
        vec2 q = mat2(cos(roll),-sin(roll),sin(roll),cos(roll))*coord/scale;
        // Classify the centre, not the individual fragments. No half-openings sliced by the rim.
        float x = sin((mid.x-fract(row*.5))*stepX);
        float y = mid.y/11.+.17*x*x;
        float clearance = length(vec2(.75*x,y-.161));
        float room = min(.053+.77*smoothstep(-.05,.41,y+.27)-abs(x),
                         .59-.31*abs(x)+.105*cos(abs(x)*10.)-y);
        if (clearance>.212 && room>.01 && seed>.09) {
            vec3 iris = watch(c,q,504.+seed*65.+25.*(1.-side),seed,.04,t);
            c = mix(c,iris,(.58+.35*seed)*smoothstep(.01,.091,room));
        }
        c = watch(c,local/.228,602.,.07,1.,t);
    }
    // Push the central surge up a little ahead of the unfolding veil.
    float tendril = exp(-side*18.)*(1.-smoothstep(.05,.45,h))*smoothstep(-.46,-.11,h);
    c += scarlet*tendril*(.40+silk+.6*f);
    float cover = front*skirt*fade;
    c *= cover;
    alpha *= cover;
    // Secondary curtains trail from the high folds. Narrow streams light up in reverse
    // sequence and recede into the canopy before the last aperture shuts.
    if (h<.53 && side>.11) {
        float fan = side-.062*sin(h*7.+drift+.7*sign(v.x))-.035*cos(16.*h-2.*u);
        float drop = .093*cos(fan*23.-1.3)+.05*cos(fan*48.+drift);
        float base = smoothstep(-.38,.26,h+drop+.18-.44*side);
        float hang = base*smoothstep(.12,.42,side)*(1.-smoothstep(.23,.53,h));
        float roll = undertow(vec2(fan*22.,h*3.7-2.*u));
        float streak = .5+.5*sin(163.*fan+8.*roll+3.*sin(42.*fan));
        float thread = pow(streak,7.)*(.32+.72*roll);
        float k = hang*fade*front*smoothstep(.21,.68,lift);
        c += k*(scarlet*(.44*thread+.32*roll)+fire*.29*pow(streak,23.)*roll)*(1.-.7*alpha);
        alpha += (1.-alpha)*.67*k*roll;
    }
    return vec4(c,alpha);
}

vec4 crimsonSky(vec2 p) {
    float t = Crimson.x;
    vec3 ray = normalize(vec3(p*(Disc.w/64.),1.));
    float a = Crimson.w;
    vec3 axis = vec3(ray.x,ray.y*cos(a)-ray.z*sin(a),ray.y*sin(a)+ray.z*cos(a));
    if (axis.z <= 0.) return vec4(0.);
    vec2 q = axis.xy / (axis.z*Crimson.z);
    float r = length(q);
    float rise = smoothstep(395.,580.,t);
    float heat = smoothstep(247.,390.,t)*(1.-smoothstep(460.,558.,t));
    float edge = abs(r-1.);
    float tide = 1.-smoothstep(411.,569.,t);
    vec3 hue = mix(vec3(.30,.63,1.),scarlet,tide);
    float breath = .87+.13*cos(t*.073);
    float angle = atan(q.y,q.x+.00001);
    float flare = pow(.5+.5*sin(angle*39.+5.*sin(angle*13.+t*.027)+t*.044),3.);
    float glow = exp(-edge*6.)*(.32+.16*flare*tide)+.51*exp(-edge*47.);
    vec4 col = vec4(hue*glow*breath,0.);
    if (rise>0.) {
        vec4 shroud = mantle(ray.xy,t,rise);
        col = shroud + col*(1.-shroud.a);
    }
    if (r < 1.009) {
        float cover = 1.-smoothstep(.996,1.004,r);
        float z = sqrt(max(0.,1.-r*r));
        float wet = 1.;
        float foam = 0.;
        if (rise>0.) {
            // The lower basins empty first. The ragged shore contracts into a last uplifted thread.
            float field = length((q-vec2(0.,.72*rise))*vec2(1.+.6*rise,1.));
            float d = 1.15*(1.-rise)-field + .18*(undertow(7.*q-vec2(0.,t*.027))-.5);
            wet = smoothstep(-.04,.04,d)*(1.-smoothstep(.94,1.,rise));
            foam = exp(-40.*abs(d))*(1.-smoothstep(.88,1.,rise));
        }
        vec3 land = vec3(0.);
        if (wet < 1.) land = surface(q*28.,r*28.);
        if (wet > 0.) {
            vec3 water = redSea(q,r,t,heat,rise);
            // Fine traces of the original basins below the flooded hemisphere.
            for (int i=0;i<8;i++) {
                float d = length(q-basins[i].xy/28.)-basins[i].z/28.;
                water *= 1.-.20*(1.-smoothstep(-.02,.01,d));
                water += .11*fire*exp(-120.*abs(d));
            }
            land = mix(land,water,wet);
        }
        land += fire*foam*.85 + mix(vec3(.35,.67,1.),vec3(1.,.21,.115),tide)*(.25*pow(1.-z,2.)+.52*exp(-edge*88.));
        col = mix(col,vec4(land,1.),cover);
    }
    // The draining sea stretches above the craters before its last tendrils detach.
    if (t>406. && t<593. && ray.y<.29) {
        float pull = smoothstep(406.,486.,t)*(1.-smoothstep(541.,593.,t));
        float y = ray.y + .12*rise;
        float column = smoothstep(-.12,.035,y)*(1.-smoothstep(.11,.29,ray.y));
        float warp = undertow(vec2(ray.x*14.,ray.y*7.-t*.05));
        float bridge = abs(ray.x+.073*(warp-.5))/(.025+.13*abs(y-.095));
        float fibers = .38+.62*pow(.5+.5*cos(bridge*11.+warp*8.),2.);
        float stream = column*pull*exp(-.57*bridge)*fibers;
        col.rgb = mix(col.rgb,scarlet*1.38+fire*.18,stream);
        col.a = max(col.a,stream);
    }
    // Dim the edge of the finite sky sheet, including at wide fields of view.
    return col*(1.-smoothstep(54.,63.9,max(abs(p.x),abs(p.y))));
}
