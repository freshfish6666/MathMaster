package com.freshfish.mathmaster.client.entity;

record CityHuskLeg(float upperLength, float lowerLength, float restY, float restZ,
                   float restHip, float restKnee, float bend) {
    static CityHuskLeg from(float hipY, float hipZ, float kneeY, float kneeZ, float ankleY, float ankleZ) {
        float upperY = kneeY - hipY, upperZ = kneeZ - hipZ;
        float lowerY = ankleY - kneeY, lowerZ = ankleZ - kneeZ;
        float hip = (float)Math.atan2(upperZ, upperY);
        return new CityHuskLeg((float)Math.hypot(upperY, upperZ), (float)Math.hypot(lowerY, lowerZ),
                ankleY - hipY, ankleZ - hipZ, hip, (float)Math.atan2(lowerZ, lowerY) - hip,
                Math.copySign(1F, upperY * lowerZ - upperZ * lowerY));
    }

    float dropToReach(float lift, float advance) {
        float extended = upperLength + lowerLength - .006F;
        float depth = restZ + advance;
        float verticalReach = (float)Math.sqrt(Math.max(0, extended * extended - depth * depth));
        return Math.max(0, -restY - lift - verticalReach);
    }

    Angles pose(float lift, float advance, float drop) {
        float y = restY + lift + drop, z = restZ + advance;
        float radius = (float)Math.hypot(y, z);
        float hip = (float)Math.atan2(z, y)
                - bend * arcCos((upperLength * upperLength + radius * radius - lowerLength * lowerLength)
                                 / (2 * upperLength * radius));
        float knee = bend * arcCos((radius * radius - upperLength * upperLength - lowerLength * lowerLength)
                                    / (2 * upperLength * lowerLength));
        return new Angles(wrap(hip - restHip), wrap(knee - restKnee));
    }

    private static float arcCos(float cosine) {
        return (float)Math.acos(Math.max(-1, Math.min(1, cosine)));
    }

    private static float wrap(float radians) {
        return (float)Math.atan2(Math.sin(radians), Math.cos(radians));
    }

    record Angles(float hip, float knee) {
        float ankle() {
            return -hip - knee;
        }
    }
}
