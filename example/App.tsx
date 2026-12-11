import React, {useEffect, useState} from 'react';
import {SafeAreaView, StyleSheet, Text, View} from 'react-native';
import {initialize, IndieBoostBanner} from 'indie-boost-react-native';

const APP_KEY = 'YOUR_APP_SDK_KEY';

export default function App() {
  const [status, setStatus] = useState('Starting Indie Boost…');

  useEffect(() => {
    initialize({appKey: APP_KEY})
      .then(() => setStatus('Indie Boost initialized'))
      .catch(error => setStatus(`Indie Boost unavailable: ${error.message}`));
  }, []);

  return (
    <SafeAreaView style={styles.root}>
      <View style={styles.content}>
        <Text style={styles.title}>Your App</Text>
        <Text>{status}</Text>
      </View>
      <IndieBoostBanner />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  root: {flex: 1, backgroundColor: '#fff'},
  content: {flex: 1, alignItems: 'center', justifyContent: 'center'},
  title: {fontSize: 24, fontWeight: '700', marginBottom: 12},
});
