module.exports = {
  dependency: {
    platforms: {
      android: {
        sourceDir: './android',
        packageImportPath: 'import com.tfort.indieboost.IndieBoostReactNativePackage;',
        packageInstance: 'new IndieBoostReactNativePackage()',
      },
    },
  },
};
