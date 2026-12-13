package com.ham.pdcwriter;

/* JADX INFO: loaded from: classes.dex */
public class Dsp {
    public java.lang.Class<?> beanCls;
    public java.lang.Object conv;
    public java.lang.Class<?> convIface;
    public java.lang.Object idm;
    public java.lang.reflect.Method mGetAList;
    public java.lang.reflect.Method mGetAParam;
    public java.lang.reflect.Method mGetCh;
    public java.lang.reflect.Method mGetContact;
    public java.lang.reflect.Method mGetCurCh;
    public java.lang.reflect.Method mGetDList;
    public java.lang.reflect.Method mGetDParam;
    public java.lang.reflect.Method mGetSumContact;
    public java.lang.reflect.Method mGetZoneChs;
    public java.lang.reflect.Method mGetZones;
    public java.lang.reflect.Method mSetCh;
    public java.lang.reflect.Method mSetChParam;
    public java.lang.reflect.Method mSetContact;
    public java.lang.reflect.Method mSetZoneCh;
    public java.lang.reflect.Method mGetRxGroups;
    public java.lang.reflect.Method mGetRxGroupItems;
    public java.lang.reflect.Method mAddRxGroupItem;
    public java.lang.reflect.Method mDelRxGroupItem;
    public java.lang.Object rcdb;
    public java.lang.Object rcdbDmr;
    public java.lang.Object roamScan;
    public java.lang.reflect.Method mGetScanConfigs;
    public java.lang.reflect.Method mGetRoamConfigs;
    public java.lang.reflect.Method mGetSumPriorScan;
    public java.lang.reflect.Method mGetPriorScanConfig;
    public java.lang.reflect.Method mGetDEmergency;
    public java.lang.Object wrap;

    public static com.ham.pdcwriter.Dsp connect() throws java.lang.Exception {
        Dsp dsp = new Dsp();
        Throwable directError = null;
        try {
            android.os.IBinder binder = (android.os.IBinder) java.lang.Class.forName("android.os.ServiceManager")
                    .getMethod("getService", java.lang.String.class).invoke(null, "dsp_service");
            if (binder == null) throw new java.lang.Exception("dsp_service binder null");
            java.lang.Class<?> idmCls = java.lang.Class.forName("android.dsp.IDspManager");
            dsp.idm = java.lang.Class.forName("android.dsp.IDspManager$Stub")
                    .getMethod("asInterface", android.os.IBinder.class).invoke(null, binder);
            dsp.convIface = java.lang.Class.forName("android.dsp.ens.IEnsConventionalManager");
            dsp.conv = idmCls.getMethod("getEnsConventionalManager", new java.lang.Class[0])
                    .invoke(dsp.idm, new java.lang.Object[0]);
            dsp.wrap = java.lang.Class.forName("android.dsp.ens.EnsConventionalManager")
                    .getConstructor(idmCls).newInstance(dsp.idm);
            try { dsp.rcdb = idmCls.getMethod("getRcdbEnsManager", new java.lang.Class[0])
                    .invoke(dsp.idm, new java.lang.Object[0]); } catch (Throwable ignored) { }
            try { dsp.beanCls = java.lang.Class.forName("android.dsp.ens.bean.DigitalChannel_t"); } catch (Throwable ignored) { }
            bindMethods(dsp);
        } catch (Throwable error) {
            directError = error;
        }

        if (dsp.mGetZones == null || dsp.mGetZoneChs == null || dsp.mGetCurCh == null) {
            try {
                java.lang.Class<?> activityThread = java.lang.Class.forName("android.app.ActivityThread");
                Object app = activityThread.getMethod("currentApplication").invoke(null);
                if (app == null) throw new java.lang.Exception("application context null");
                Object manager = app.getClass().getMethod("getSystemService", java.lang.String.class)
                        .invoke(app, "dsp_service");
                if (manager == null) throw new java.lang.Exception("getSystemService dsp_service null");
                Object conv = manager.getClass().getMethod("getEnsConventionalManager", new java.lang.Class[0])
                        .invoke(manager, new java.lang.Object[0]);
                if (conv == null) throw new java.lang.Exception("getEnsConventionalManager null");
                dsp = new Dsp();
                dsp.idm = manager;
                dsp.conv = conv;
                dsp.convIface = conv.getClass();
                dsp.wrap = conv;
                try { dsp.rcdb = manager.getClass().getMethod("getRcdbEnsManager", new java.lang.Class[0])
                        .invoke(manager, new java.lang.Object[0]); } catch (Throwable ignored) { }
                try { dsp.beanCls = java.lang.Class.forName("android.dsp.ens.bean.DigitalChannel_t"); } catch (Throwable ignored) { }
                bindMethods(dsp);
            } catch (Throwable proxyError) {
                String first = directError == null ? "unknown" : directError.toString();
                throw new java.lang.Exception("DSP服务不可用；direct=" + first + "；fallback=" + proxyError, proxyError);
            }
        }
        if (dsp.mGetZones == null || dsp.mGetZoneChs == null || dsp.mGetCurCh == null) {
            throw new java.lang.Exception("DSP服务缺少区域/信道读取接口");
        }
        return dsp;
    }

    private static void bindMethods(Dsp dsp) {
        java.lang.Class<?> c = dsp.convIface;
        java.lang.Class<?> i = java.lang.Integer.TYPE;
        dsp.mSetChParam = optionalMethod(dsp.wrap == null ? c : dsp.wrap.getClass(), "HRCPP_ENS_C_Set_ChannelParameter", i, i, int[].class, i, i, i, i, i, i, i, i, i, i, i, i, i);
        dsp.mGetZones = optionalMethod(c, "ENS_C_Get_ZoneList");
        dsp.mGetZoneChs = optionalMethod(c, "ENS_C_Get_ZoneOfChannelList", i);
        dsp.mGetCurCh = optionalMethod(c, "ENS_C_Get_CurrentZoneChannelInfo");
        dsp.mGetDList = optionalMethod(c, "ENS_C_Get_DigitalChList");
        dsp.mGetAList = optionalMethod(c, "ENS_C_Get_AnalogChList");
        dsp.mGetDParam = optionalMethod(c, "ENS_C_Get_DigitalChParam", i);
        dsp.mGetAParam = optionalMethod(c, "ENS_C_Get_AnalogChParam", i);
        java.lang.Class<?> rcdbIface = null;
        try { rcdbIface = java.lang.Class.forName("android.dsp.rcdb.IRcdbEnsManager"); } catch (Throwable ignored) { }
        if (rcdbIface != null && dsp.beanCls != null) {
            dsp.mGetCh = optionalMethod(rcdbIface, "getDigitalChannel_t", i);
            dsp.mSetCh = optionalMethod(rcdbIface, "setDigitalChannel_t", i, dsp.beanCls);
        }
        dsp.mSetContact = optionalMethod(c, "HRCPP_ENS_C_Set_ContactConfig", byte[].class, i, i, i, i, i, java.lang.String.class);
        dsp.mGetSumContact = optionalMethod(c, "ENS_C_Get_SumOfContact");
        dsp.mGetContact = optionalMethod(c, "ENS_C_Get_DContact", i);
        dsp.mSetZoneCh = optionalMethod(c, "HRCPP_ENS_C_Set_ZoneChannel", i, i, i);
        dsp.mGetRxGroups = optionalMethod(c, "getRxGroupList");
        dsp.mGetRxGroupItems = optionalMethod(c, "getCallOfRxGroupList", i);
        dsp.mAddRxGroupItem = optionalMethod(c, "addEnsCCallIdInRxGroupList", i, i);
        dsp.mDelRxGroupItem = optionalMethod(c, "deleteEnsCCallIdInRxGroupList", i, i);
    }


    private static void bindAuxiliary(Dsp dsp) {
        Class<?> i = Integer.TYPE;
        try {
            Object ens = invokeApi(dsp.idm, "android.dsp.IDspManager", "getIEnsManager");
            Object roam = invokeApi(ens, "android.dsp.ens.IEnsManager", "getIEnsCRoamScanManager");
            dsp.roamScan = roam;
            if (roam != null) {
                dsp.mGetScanConfigs = optionalMethod(roam.getClass(), "getEnsCScanConfigList");
                dsp.mGetRoamConfigs = optionalMethod(roam.getClass(), "getEnsCRoamConfigList");
            }
            dsp.rcdbDmr = invokeApi(dsp.idm, "android.dsp.IDspManager", "getRcdbDmrManager");
            if (dsp.rcdbDmr != null) {
                dsp.mGetSumPriorScan = optionalMethod(dsp.rcdbDmr.getClass(), "getSumofPriDigScanList");
                dsp.mGetPriorScanConfig = optionalMethod(dsp.rcdbDmr.getClass(),
                        "getPriorDigitalCHScanConfiguration_t", i);
            }
            dsp.mGetDEmergency = optionalMethod(dsp.convIface, "ENS_C_Get_DEmgSystemParam", i);
        } catch (Throwable ignored) { }
    }

    private static Object invokeApi(Object target, String className, String name) {
        if (target == null) return null;
        try { return Class.forName(className).getMethod(name).invoke(target); } catch (Throwable ignored) { }
        return invokeNoArg(target, name);
    }
    private static Object invokeNoArg(Object target, String name) {
        if (target == null) return null;
        try { return target.getClass().getMethod(name).invoke(target); } catch (Throwable ignored) { }
        try { return Class.forName(target.getClass().getName()).getMethod(name).invoke(target); } catch (Throwable ignored) { }
        return null;
    }
    private static java.lang.reflect.Method optionalMethod(java.lang.Class<?> c, String name, java.lang.Class<?>... args) {
        try { return c.getMethod(name, args); } catch (Throwable ignored) { return null; }
    }
    public static java.lang.Object fld(java.lang.Object obj, java.lang.String str) {
        if (obj == null) {
            return null;
        }
        for (java.lang.Class<?> superclass = obj.getClass(); superclass != null && superclass != java.lang.Object.class; superclass = superclass.getSuperclass()) {
            try {
                java.lang.reflect.Field declaredField = superclass.getDeclaredField(str);
                declaredField.setAccessible(true);
                return declaredField.get(obj);
            } catch (java.lang.NoSuchFieldException e) {
            } catch (java.lang.Throwable th) {
                return null;
            }
        }
        return null;
    }

    public static int gi(java.lang.Object obj, java.lang.String str) {
        java.lang.Object objFld = fld(obj, str);
        if (objFld instanceof java.lang.Number) {
            return ((java.lang.Number) objFld).intValue();
        }
        if (objFld != null) {
            try {
                return java.lang.Integer.parseInt(java.lang.String.valueOf(objFld).trim());
            } catch (java.lang.NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    public static long gl(java.lang.Object obj, java.lang.String str) {
        java.lang.Object objFld = fld(obj, str);
        if (objFld instanceof java.lang.Number) {
            return ((java.lang.Number) objFld).longValue();
        }
        return 0L;
    }

    public static java.lang.String gs(java.lang.Object obj, java.lang.String str) {
        java.lang.Object objFld = fld(obj, str);
        return objFld == null ? "" : ChineseText.clean(java.lang.String.valueOf(objFld));
    }

    public java.util.List<java.lang.Object> zones() throws java.lang.Exception {
        return (java.util.List) this.mGetZones.invoke(this.conv, new java.lang.Object[0]);
    }

    public java.util.List<java.lang.Object> zoneChannels(int i) throws java.lang.Exception {
        return (java.util.List) this.mGetZoneChs.invoke(this.conv, java.lang.Integer.valueOf(i));
    }

    public java.lang.Object currentChannel() throws java.lang.Exception {
        return this.mGetCurCh.invoke(this.conv, new java.lang.Object[0]);
    }

    public java.util.List<java.lang.Object> digitalChs() throws java.lang.Exception {
        return (java.util.List) this.mGetDList.invoke(this.conv, new java.lang.Object[0]);
    }

    public java.lang.Object digitalParam(int i) throws java.lang.Exception {
        return this.mGetDParam.invoke(this.conv, java.lang.Integer.valueOf(i));
    }

    public java.lang.Object analogParam(int i) throws java.lang.Exception {
        return this.mGetAParam.invoke(this.conv, java.lang.Integer.valueOf(i));
    }

    public java.util.List<java.lang.Object> programFunctions() throws java.lang.Exception {
        java.lang.Object objInvoke = this.idm.getClass().getMethod("getCommonManager", new java.lang.Class[0]).invoke(this.idm, new java.lang.Object[0]);
        return (java.util.List) objInvoke.getClass().getMethod("getProgramFunction", new java.lang.Class[0]).invoke(objInvoke, new java.lang.Object[0]);
    }

    public int writeChannelParams(int i, int i2, int[] iArr, long j, long j2, int i3, int i4) throws java.lang.Exception {
        return writeChannelParams(i, i2, iArr, 0, 0, 0, j, j2, 0, i3, i4, 0);
    }

    public int writeChannelParams(int i, int i2, int[] iArr, int i3, int i4, int i5, long j, long j2, int i6, int i7, int i8, int i9) throws java.lang.Exception {
        return ((java.lang.Integer) this.mSetChParam.invoke(this.wrap, java.lang.Integer.valueOf(i), java.lang.Integer.valueOf(i2), iArr, java.lang.Integer.valueOf(i3), java.lang.Integer.valueOf(i4), java.lang.Integer.valueOf(i5), java.lang.Integer.valueOf((int) j), java.lang.Integer.valueOf((int) j2), java.lang.Integer.valueOf(i6), java.lang.Integer.valueOf(i7), java.lang.Integer.valueOf(i8), 0, 0, java.lang.Integer.valueOf(i9), 0, 0)).intValue();
    }

    public int rcdbPosForAlias(java.lang.String str) throws java.lang.Exception {
        java.util.List<java.lang.Object> listDigitalChs = digitalChs();
        for (int i = 0; i < listDigitalChs.size(); i++) {
            if (str.equals(gs(listDigitalChs.get(i), "ChannelAlias"))) {
                return i;
            }
        }
        return -1;
    }

    public int writeAlias(int i, java.lang.String str) throws java.lang.Exception {
        java.lang.Object objInvoke = this.mGetCh.invoke(this.rcdb, java.lang.Integer.valueOf(i));
        if (objInvoke == null) {
            return -1;
        }
        java.lang.Object objNewInstance = this.beanCls.newInstance();
        for (java.lang.reflect.Field field : this.beanCls.getFields()) {
            if (field.getType().isPrimitive() || field.getType() == java.lang.String.class) {
                try {
                    field.set(objNewInstance, field.get(objInvoke));
                } catch (java.lang.Throwable th) {
                }
            }
        }
        this.beanCls.getField("ChannelAlias").set(objNewInstance, ChineseText.toDevice(str));
        return ((java.lang.Integer) this.mSetCh.invoke(this.rcdb, java.lang.Integer.valueOf(i), objNewInstance)).intValue();
    }

    public java.lang.String readAliasAt(int i) throws java.lang.Exception {
        java.lang.Object objInvoke = this.mGetCh.invoke(this.rcdb, java.lang.Integer.valueOf(i));
        if (objInvoke == null) {
            return null;
        }
        return gs(objInvoke, "ChannelAlias");
    }

    public int contactAdd(int i, int i2, java.lang.String str) throws java.lang.Exception {
        return ((java.lang.Integer) this.mSetContact.invoke(this.conv, new byte[8], java.lang.Integer.valueOf(i), 1, 0, 0, java.lang.Integer.valueOf(i2), ChineseText.toDevice(str))).intValue();
    }

    public int contactEdit(int i, int i2, java.lang.String str) throws java.lang.Exception {
        return ((java.lang.Integer) this.mSetContact.invoke(this.conv, new byte[8], java.lang.Integer.valueOf(i), 2, 0, java.lang.Integer.valueOf(i2), 0, ChineseText.toDevice(str))).intValue();
    }

    public int contactDel(int i, int i2) throws java.lang.Exception {
        return ((java.lang.Integer) this.mSetContact.invoke(this.conv, new byte[8], java.lang.Integer.valueOf(i), 0, 0, java.lang.Integer.valueOf(i2), 0, null)).intValue();
    }

    public java.util.List<java.lang.String[]> contacts() throws java.lang.Exception {
        java.util.ArrayList arrayList = new java.util.ArrayList();
        int iIntValue = ((java.lang.Integer) this.mGetSumContact.invoke(this.conv, new java.lang.Object[0])).intValue();
        for (int i = 0; i < iIntValue; i++) {
            java.lang.Object objInvoke = this.mGetContact.invoke(this.conv, java.lang.Integer.valueOf(i));
            arrayList.add(new java.lang.String[]{gs(objInvoke, "CallID"), gs(objInvoke, "CallAlias"), java.lang.String.valueOf(gi(objInvoke, "CallType"))});
        }
        return arrayList;
    }

    public java.lang.Object digitalBean(int index) throws java.lang.Exception {
        if (this.mGetCh == null || this.rcdb == null) throw new java.lang.Exception("数字信道完整参数读取接口不可用");
        return this.mGetCh.invoke(this.rcdb, java.lang.Integer.valueOf(index));
    }


    public java.util.List<java.lang.Object> scanConfigs() throws java.lang.Exception {
        try {
            if (mGetScanConfigs != null && roamScan != null) {
                java.util.List<java.lang.Object> list = (java.util.List<java.lang.Object>) mGetScanConfigs.invoke(roamScan);
                if (list != null && !list.isEmpty()) return list;
            }
        } catch (Throwable ignored) { }
        java.util.ArrayList<java.lang.Object> out = new java.util.ArrayList<>();
        for (String name : RcdbNameStore.scanNames()) out.add(Named.scan(name));
        return out;
    }
    public java.util.List<java.lang.Object> roamConfigs() throws java.lang.Exception {
        try {
            if (mGetRoamConfigs != null && roamScan != null) {
                java.util.List<java.lang.Object> list = (java.util.List<java.lang.Object>) mGetRoamConfigs.invoke(roamScan);
                if (list != null && !list.isEmpty()) return list;
            }
        } catch (Throwable ignored) { }
        java.util.ArrayList<java.lang.Object> out = new java.util.ArrayList<>();
        for (String name : RcdbNameStore.roamNames()) out.add(Named.roam(name));
        return out;
    }
    public java.util.List<java.lang.Object> priorScanConfigs() throws java.lang.Exception {
        try {
            if (rcdbDmr != null && mGetSumPriorScan != null && mGetPriorScanConfig != null) {
                int n = ((Integer) mGetSumPriorScan.invoke(rcdbDmr)).intValue();
                java.util.ArrayList<java.lang.Object> out = new java.util.ArrayList<>();
                for (int k = 1; k <= n; k++) {
                    Object item = mGetPriorScanConfig.invoke(rcdbDmr, k);
                    if (item != null) out.add(item);
                }
                if (!out.isEmpty()) return out;
            }
        } catch (Throwable ignored) { }
        java.util.ArrayList<java.lang.Object> out = new java.util.ArrayList<>();
        for (String name : RcdbNameStore.priorScanNames()) out.add(Named.prior(name));
        return out;
    }
    public java.util.List<java.lang.Object> digitalEmergencySystems() throws java.lang.Exception {
        try {
            if (mGetDEmergency != null) {
                java.util.ArrayList<java.lang.Object> out = new java.util.ArrayList<>();
                for (int k = 1; k <= 16; k++) {
                    Object item = mGetDEmergency.invoke(conv, k);
                    if (item == null) break;
                    String name = gs(item, "EmergencySystemAlias");
                    if (name != null && name.length() > 0) out.add(item);
                }
                if (!out.isEmpty()) return out;
            }
        } catch (Throwable ignored) { }
        java.util.ArrayList<java.lang.Object> out = new java.util.ArrayList<>();
        for (String name : RcdbNameStore.emergencyNames()) out.add(Named.emergency(name));
        return out;
    }
    public int writeDigitalBean(int index, java.lang.Object bean) throws java.lang.Exception {
        if (this.mSetCh == null || this.rcdb == null || bean == null) throw new java.lang.Exception("数字信道完整参数写入接口不可用");
        return ((java.lang.Integer) this.mSetCh.invoke(this.rcdb, java.lang.Integer.valueOf(index), bean)).intValue();
    }
    public java.util.List<java.lang.Object> rxGroups() throws java.lang.Exception {
        return (java.util.List<java.lang.Object>) this.mGetRxGroups.invoke(this.conv, new java.lang.Object[0]);
    }

    public java.util.List<java.lang.Object> rxGroupItems(int groupIndex) throws java.lang.Exception {
        return (java.util.List<java.lang.Object>) this.mGetRxGroupItems.invoke(this.conv, java.lang.Integer.valueOf(groupIndex));
    }

    public int addRxGroupCall(int groupIndex, int callId) throws java.lang.Exception {
        return ((java.lang.Integer) this.mAddRxGroupItem.invoke(this.conv,
                java.lang.Integer.valueOf(groupIndex), java.lang.Integer.valueOf(callId))).intValue();
    }

    public int deleteRxGroupCall(int groupIndex, int callId) throws java.lang.Exception {
        return ((java.lang.Integer) this.mDelRxGroupItem.invoke(this.conv,
                java.lang.Integer.valueOf(groupIndex), java.lang.Integer.valueOf(callId))).intValue();
    }
    public int setCurrent(int i, int i2) throws java.lang.Exception {
        return ((java.lang.Integer) this.mSetZoneCh.invoke(this.conv, 0, java.lang.Integer.valueOf(i + 1), java.lang.Integer.valueOf(i2 + 1))).intValue();
    }

    public static java.lang.String hz2mhz(long j) {
        if (j <= 0) {
            return "?";
        }
        java.lang.String str = java.lang.String.format("%.6f", java.lang.Double.valueOf(j / 1000000.0d));
        if (str.contains(".")) {
            return str.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return str;
    }

    public static long mhz2hz(java.lang.String str) {
        try {
            long jRound = java.lang.Math.round(java.lang.Double.parseDouble(str.trim()) * 1000000.0d);
            if (jRound > 1000000000) {
                return -1L;
            }
            return jRound;
        } catch (java.lang.Throwable th) {
            return -1L;
        }
    }
    public static class Named {
        public String ScanListAlias;
        public String RoamListAlias;
        public String EmergencySystemAlias;
        public static Named scan(String s){Named n=new Named();n.ScanListAlias=s;return n;}
        public static Named roam(String s){Named n=new Named();n.RoamListAlias=s;return n;}
        public static Named prior(String s){Named n=new Named();n.ScanListAlias=s;return n;}
        public static Named emergency(String s){Named n=new Named();n.EmergencySystemAlias=s;return n;}
    }
}

